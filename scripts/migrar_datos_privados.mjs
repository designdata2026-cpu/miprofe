// Mueve los datos personales de users/{uid} a users/{uid}/private/ y los borra del documento público.
// Sin dependencias (Node 18+). Por defecto solo muestra lo que haría.
//
//   node scripts/migrar_datos_privados.mjs --cuenta-servicio clave.json            # solo mostrar
//   node scripts/migrar_datos_privados.mjs --cuenta-servicio clave.json --aplicar  # escribir
//   node scripts/migrar_datos_privados.mjs --emulador demo-miprofe [--aplicar]
//
// La clave se descarga en Firebase Console > Configuración > Cuentas de servicio. No la subas al repo.
// Solo imprime identificadores y conteos, nunca datos personales.
import { createSign } from 'node:crypto';
import { readFileSync } from 'node:fs';

const args = process.argv.slice(2);
const option = (name) => (args.includes(name) ? args[args.indexOf(name) + 1] : undefined);
const apply = args.includes('--aplicar');
const emulator = option('--emulador');
const keyFile = option('--cuenta-servicio');
if (!emulator && !keyFile) {
  console.error('Falta --cuenta-servicio <clave.json> o --emulador <proyecto demo->');
  process.exit(1);
}
if (emulator && !emulator.startsWith('demo-')) {
  console.error('Con --emulador el proyecto debe empezar por demo-');
  process.exit(1);
}

async function accessToken(key) {
  const b64 = (o) => Buffer.from(JSON.stringify(o)).toString('base64url');
  const now = Math.floor(Date.now() / 1000);
  const unsigned = `${b64({ alg: 'RS256', typ: 'JWT' })}.${b64({
    iss: key.client_email, scope: 'https://www.googleapis.com/auth/datastore',
    aud: 'https://oauth2.googleapis.com/token', iat: now, exp: now + 3600,
  })}`;
  const signature = createSign('RSA-SHA256').update(unsigned).sign(key.private_key, 'base64url');
  const response = await fetch('https://oauth2.googleapis.com/token', {
    method: 'POST',
    body: new URLSearchParams({ grant_type: 'urn:ietf:params:oauth:grant-type:jwt-bearer', assertion: `${unsigned}.${signature}` }),
  });
  if (!response.ok) throw new Error(`No se pudo autenticar la cuenta de servicio (${response.status})`);
  return (await response.json()).access_token;
}

const key = keyFile ? JSON.parse(readFileSync(keyFile, 'utf8')) : null;
const project = emulator ?? key.project_id;
const host = emulator ? 'http://127.0.0.1:8080' : 'https://firestore.googleapis.com';
const token = emulator ? 'owner' : await accessToken(key);
const root = `projects/${project}/databases/(default)/documents`;

async function api(path, body) {
  const response = await fetch(`${host}/v1/${path}`, {
    method: body ? 'POST' : 'GET',
    headers: { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json' },
    body: body && JSON.stringify(body),
  });
  if (response.status === 404) return null;
  if (!response.ok) throw new Error(`Firestore respondió ${response.status}`);
  return response.json();
}

async function list(collection) {
  const documents = [];
  let page = '';
  do {
    const data = await api(`${root}/${collection}?pageSize=300${page}`);
    documents.push(...(data?.documents ?? []));
    page = data?.nextPageToken ? `&pageToken=${data.nextPageToken}` : '';
  } while (page);
  return documents;
}

const decode = (v) => {
  if (v === undefined) return undefined;
  if ('stringValue' in v) return v.stringValue;
  if ('integerValue' in v) return Number(v.integerValue);
  if ('doubleValue' in v) return v.doubleValue;
  if ('booleanValue' in v) return v.booleanValue;
  if ('mapValue' in v) return Object.fromEntries(Object.entries(v.mapValue.fields ?? {}).map(([k, x]) => [k, decode(x)]));
  if ('arrayValue' in v) return (v.arrayValue.values ?? []).map(decode);
  return null;
};
const encode = (v) => {
  if (typeof v === 'string') return { stringValue: v };
  if (typeof v === 'boolean') return { booleanValue: v };
  if (typeof v === 'number') return Number.isInteger(v) ? { integerValue: String(v) } : { doubleValue: v };
  if (Array.isArray(v)) return { arrayValue: { values: v.map(encode) } };
  return { mapValue: { fields: fields(v) } };
};
const fields = (o) => Object.fromEntries(Object.entries(o).filter(([, v]) => v !== undefined && v !== null).map(([k, v]) => [k, encode(v)]));
const data = (doc) => Object.fromEntries(Object.entries(doc?.fields ?? {}).map(([k, v]) => [k, decode(v)]));
const set = (path, value) => ({ update: { name: `${root}/${path}`, fields: fields(value) } });
/** Cambia solo [touched]; lo que no venga en [value] se borra del documento. */
const patch = (path, value, touched) => ({ ...set(path, value), updateMask: { fieldPaths: touched } });

// Las zonas salen de la app para no tener dos listas.
const catalog = readFileSync(new URL('../app/src/main/java/com/miprofe/app/domain/catalog/GymCatalogs.kt', import.meta.url), 'utf8');
const zones = new Map();
for (const [, id, name] of catalog.matchAll(/AburraZone\("([^"]+)", "([^"]+)"/g)) zones.set(name.toLowerCase(), id);
for (const [, name, id] of catalog.matchAll(/"([^"]+)" to "((?:med-)[^"]+)"/g)) zones.set(name.toLowerCase(), id);

const PERSONAL = ['email', 'telefono_contacto', 'peso_kg', 'estatura_cm', 'edad', 'ubicacion_base'];
const users = await list('users');
const coaches = new Map((await list('coach_profiles')).map((d) => [d.name.split('/').pop(), data(d)]));
const counts = { usuarios: users.length, aMigrar: 0, menoresDe18: 0, sinZona: 0, sellos: 0 };

for (const doc of users) {
  const uid = doc.name.split('/').pop();
  const user = data(doc);
  const writes = [];
  if (typeof user.edad === 'number' && user.edad < 18) {
    counts.menoresDe18++;
    console.log(`  menor de 18 según su perfil: ${uid}`);
  }

  const missing = async (name) => !(await api(`${root}/users/${uid}/private/${name}`));
  const coach = coaches.get(uid);

  if ((user.email || user.telefono_contacto) && (await missing('contacto'))) {
    writes.push(set(`users/${uid}/private/contacto`, { email: user.email ?? '', telefono: user.telefono_contacto ?? '' }));
  }
  // Sin año de nacimiento: la app lo pregunta y conserva estas medidas.
  if ((user.peso_kg !== undefined || user.estatura_cm !== undefined) && (await missing('cuerpo'))) {
    writes.push(set(`users/${uid}/private/cuerpo`, { peso_kg: user.peso_kg, estatura_cm: user.estatura_cm }));
  }
  const location = user.ubicacion_base ?? {};
  const isDefault = location.latitud === 6.2089 && location.longitud === -75.5678;
  const address = coach?.direccion_referencia;
  if (((location.latitud !== undefined && !isDefault) || address) && (await missing('ubicacion'))) {
    writes.push(set(`users/${uid}/private/ubicacion`, {
      latitud: location.latitud, longitud: location.longitud, direccion: address || undefined,
    }));
  }
  if (address !== undefined) writes.push(patch(`coach_profiles/${uid}`, {}, ['direccion_referencia']));

  if (PERSONAL.some((f) => user[f] !== undefined)) {
    const zone = user.zona_id || zones.get((location.barrio ?? '').toLowerCase());
    if (!zone) counts.sinZona++;
    writes.push(patch(`users/${uid}`, { zona_id: zone ?? '' }, ['zona_id', ...PERSONAL]));
  }

  // Sello: solo coaches que el admin ya verificó; revisa la lista antes de aplicar.
  if (coach && user.estado_verificacion === 'verificado' && !(await api(`${root}/coach_verificaciones/${uid}`))) {
    const studies = (coach.estudios ?? []).filter((s) => s.verificado)
      .map(({ institucion, titulo, ano }) => ({ institucion, titulo, ano }));
    if (studies.length) {
      counts.sellos++;
      console.log(`  sello para ${uid}: ${studies.map((s) => `${s.titulo} (${s.institucion})`).join('; ')}`);
      writes.push(set(`coach_verificaciones/${uid}`, { estado: 'verificado', estudios_verificados: studies }));
    }
  }

  if (!writes.length) continue;
  counts.aMigrar++;
  console.log(`${apply ? 'migrando' : 'se migraría'}: ${uid} (${writes.length} escrituras)`);
  // Un commit por usuario: o se mueve todo o no se toca nada.
  if (apply) await api(`${root}:commit`, { writes });
}

console.log(counts);
if (!apply) console.log('No se escribió nada. Añade --aplicar para hacerlo.');
