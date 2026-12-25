// Prueba las reglas contra los emuladores (Auth 9099, Firestore 8080). Sin dependencias.
//   firebase emulators:start --only auth,firestore --project demo-miprofe
//   node scripts/probar_reglas.mjs
// Borra los datos del emulador. Nunca toca un proyecto real.
import { readFileSync } from 'node:fs';

const PROJECT = 'demo-miprofe';
const FIRESTORE = 'http://127.0.0.1:8080';
const AUTH = 'http://127.0.0.1:9099';
const ROOT = `projects/${PROJECT}/databases/(default)/documents`;
const YEAR = new Date().getFullYear();

const call = async (url, method, body, token) => {
  const response = await fetch(url, {
    method,
    headers: { 'Content-Type': 'application/json', ...(token && { Authorization: `Bearer ${token}` }) },
    body: body && JSON.stringify(body),
  });
  return { status: response.status, body: await response.json().catch(() => null) };
};

const encode = (v) => {
  if (v === null) return { nullValue: null };
  if (typeof v === 'string') return { stringValue: v };
  if (typeof v === 'boolean') return { booleanValue: v };
  if (typeof v === 'number') return { integerValue: String(v) };
  if (Array.isArray(v)) return { arrayValue: { values: v.map(encode) } };
  return { mapValue: { fields: fields(v) } };
};
const fields = (o) => Object.fromEntries(Object.entries(o).map(([k, v]) => [k, encode(v)]));

const set = (path, value) => ({ update: { name: `${ROOT}/${path}`, fields: fields(value) } });
const patch = (path, value) => ({ ...set(path, value), updateMask: { fieldPaths: Object.keys(value) } });
const remove = (path) => ({ delete: `${ROOT}/${path}` });
const stamped = (path, value, field) => ({ ...set(path, value), updateTransforms: [{ fieldPath: field, setToServerValue: 'REQUEST_TIME' }] });

const commit = (user, writes) => call(`${FIRESTORE}/v1/${ROOT}:commit`, 'POST', { writes }, user.token);
const read = (user, path) => call(`${FIRESTORE}/v1/${ROOT}/${path}`, 'GET', null, user.token);

let failures = 0;
let total = 0;
async function expect(label, allowed, request) {
  const { status } = await request;
  total++;
  // 404 significa que las reglas dejaron leer y el documento no existe.
  const passed = allowed ? status === 200 || status === 404 : status === 403;
  if (!passed) {
    failures++;
    console.log(`FALLA ${label}: se esperaba ${allowed ? 'permitido' : 'negado'} y respondió ${status}`);
  }
}

async function account(email) {
  const url = `${AUTH}/identitytoolkit.googleapis.com/v1/accounts:signUp?key=fake`;
  const { body } = await call(url, 'POST', { email, password: 'secreto123', returnSecureToken: true });
  return { uid: body.localId, token: body.idToken, email };
}

async function admin() {
  const user = await account('admin@ejemplo.test');
  await call(`${AUTH}/identitytoolkit.googleapis.com/v1/projects/${PROJECT}/accounts:update`, 'POST',
    { localId: user.uid, customAttributes: '{"admin":true}' }, 'owner');
  const url = `${AUTH}/identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=fake`;
  const { body } = await call(url, 'POST', { email: user.email, password: 'secreto123', returnSecureToken: true });
  return { ...user, token: body.idToken };
}

const profile = (rol) => ({
  nombre: rol, rol, estado_verificacion: rol === 'coach' ? 'pendiente' : 'verificado', activo: true, zona_id: 'med-belen',
});
const registration = (u, rol, year = YEAR - 30) => [
  set(`users/${u.uid}`, profile(rol)),
  set(`users/${u.uid}/private/contacto`, { email: u.email, telefono: '' }),
  set(`users/${u.uid}/private/cuerpo`, { anio_nacimiento: year, mayor_de_edad: true }),
  set(`${rol === 'coach' ? 'coach' : 'student'}_profiles/${u.uid}`, { user_id: u.uid }),
];
const proposal = (from, to, tipo) => ({ emisor_id: from.uid, receptor_id: to.uid, tipo, estado: 'pendiente' });
const offer = (from, to, tipo, extra = {}) =>
  ({ ...proposal(from, to, tipo), oferta_tarifa_cop: 60000, horario_propuesto: 'LUN', mensaje: 'hola', ...extra });
// La contraoferta tal como la escribe la app; [extra] sirve para forzar escrituras no permitidas.
const counter = (path, me, other, ya, before, next, extra = {}) => patch(path, {
  oferta_tarifa_cop: next[0], horario_propuesto: next[1], turno_de: other.uid,
  contraofertaron: [...ya.map((u) => u.uid), me.uid], precio_anterior: before[0], horario_anterior: before[1], ...extra,
});
const link = (student, coach, id) => set(`vinculos/${student.uid}_${coach.uid}`,
  { alumno_id: student.uid, coach_id: coach.uid, propuesta_id: id });

async function suite(file, strict) {
  console.log(`== ${file}`);
  await call(`${FIRESTORE}/emulator/v1/${ROOT}`, 'DELETE');
  await call(`${AUTH}/emulator/v1/projects/${PROJECT}/accounts`, 'DELETE');
  const content = readFileSync(new URL(`../${file}`, import.meta.url), 'utf8');
  const loaded = await call(`${FIRESTORE}/emulator/v1/projects/${PROJECT}:securityRules`, 'PUT', { rules: { files: [{ content }] } });
  if (loaded.status !== 200) throw new Error(`No se cargaron las reglas: ${JSON.stringify(loaded.body)}`);

  const ana = await account('ana@ejemplo.test');
  const leo = await account('leo@ejemplo.test');
  const sol = await account('sol@ejemplo.test');
  const boss = await admin();
  await expect('registro de alumno', true, commit(ana, registration(ana, 'alumno')));
  await expect('registro de coach', true, commit(leo, registration(leo, 'coach')));
  await expect('registro de otro alumno', true, commit(sol, registration(sol, 'alumno')));

  // El coach nace en borrador y publica con todo en un lote, como la app.
  const pub = await account('pub@ejemplo.test');
  await expect('registro de coach en borrador', true, commit(pub, [
    ...registration(pub, 'coach').slice(0, 3),
    set(`coach_profiles/${pub.uid}`, { user_id: pub.uid, estado_publicacion: 'borrador' })]));
  await expect('el coach publica en un lote', true, commit(pub, [
    patch(`users/${pub.uid}`, { ...profile('coach'), perfil_completado: true }),
    set(`users/${pub.uid}/private/contacto`, { email: pub.email, telefono: '' }),
    set(`users/${pub.uid}/private/cuerpo`, { anio_nacimiento: YEAR - 30, mayor_de_edad: true }),
    set(`users/${pub.uid}/private/ubicacion`, { latitud: 6, longitud: -75 }),
    stamped(`users/${pub.uid}/consentimientos/u1`, { tipo: 'ubicacion', otorgado: true }, 'fecha'),
    patch(`coach_profiles/${pub.uid}`, { user_id: pub.uid, estado_publicacion: 'publicado' }),
    set(`users/${pub.uid}/private/onboarding`, { rol: 'coach', paso: 5 })]));

  const kid = await account('menor@ejemplo.test');
  await expect('un menor no guarda año', false, commit(kid, registration(kid, 'alumno', YEAR - 15)));

  for (const name of ['salud', 'ubicacion', 'onboarding', 'avisos', 'medidas']) {
    await expect(`dueño escribe ${name}`, true, commit(ana, [set(`users/${ana.uid}/private/${name}`, { a: 'b' })]));
  }
  await expect('nombre privado desconocido', false, commit(ana, [set(`users/${ana.uid}/private/otro`, { a: 'b' })]));
  const vistos = { avisos_vistos: ['p1|pendiente|0|false'] };
  await expect('dueño marca avisos vistos', true, commit(ana, [patch(`users/${ana.uid}/private/avisos`, vistos)]));
  await expect('ajeno no marca avisos vistos', false, commit(sol, [patch(`users/${ana.uid}/private/avisos`, vistos)]));
  await expect('admin no marca avisos vistos', false, commit(boss, [patch(`users/${ana.uid}/private/avisos`, vistos)]));
  for (const name of ['contacto', 'cuerpo', 'salud', 'ubicacion', 'onboarding', 'medidas']) {
    await expect(`ajeno no lee ${name}`, false, read(sol, `users/${ana.uid}/private/${name}`));
    await expect(`coach sin vínculo no lee ${name}`, false, read(leo, `users/${ana.uid}/private/${name}`));
    if (name !== 'contacto') await expect(`admin no lee ${name}`, false, read(boss, `users/${ana.uid}/private/${name}`));
  }
  await expect('admin lee contacto', true, read(boss, `users/${ana.uid}/private/contacto`));
  await expect('dueño lee cuerpo', true, read(ana, `users/${ana.uid}/private/cuerpo`));
  await expect('admin escribe revisión', true, commit(boss, [set(`users/${ana.uid}/private/revision`, { motivo: 'x' })]));
  await expect('dueño lee revisión', true, read(ana, `users/${ana.uid}/private/revision`));
  await expect('dueño no escribe revisión', false, commit(ana, [set(`users/${ana.uid}/private/revision`, { motivo: 'y' })]));

  await expect('coach propone', true, commit(leo, [set('connection_proposals/p1', proposal(leo, ana, 'coach_a_alumno'))]));
  await expect('sin aceptar no hay vínculo (emisor)', false, commit(leo, [link(ana, leo, 'p1')]));
  await expect('sin aceptar no hay vínculo (receptor)', false, commit(ana, [link(ana, leo, 'p1')]));
  await expect('aceptar sin crear vínculo', true, commit(ana, [patch('connection_proposals/p1', { estado: 'aceptada' })]));
  await expect('quien envió no crea el vínculo', false, commit(leo, [link(ana, leo, 'p1')]));
  await expect('propuesta de otros no sirve', false, commit(sol, [link(sol, leo, 'p1')]));
  await expect('quien aceptó crea el vínculo', true, commit(ana, [link(ana, leo, 'p1')]));
  await expect('el vínculo no se borra', false, commit(ana, [remove(`vinculos/${ana.uid}_${leo.uid}`)]));
  await expect('tras aceptar, coach lee contacto', true, read(leo, `users/${ana.uid}/private/contacto`));
  await expect('tras aceptar, alumno lee contacto', true, read(ana, `users/${leo.uid}/private/contacto`));
  for (const name of ['cuerpo', 'salud', 'ubicacion', 'medidas']) {
    await expect(`con vínculo sigue sin ver ${name}`, false, read(leo, `users/${ana.uid}/private/${name}`));
  }

  await expect('alumno propone', true, commit(sol, [set('connection_proposals/p2', proposal(sol, leo, 'alumno_a_coach'))]));
  await expect('aceptar y vincular en un lote', true,
    commit(leo, [patch('connection_proposals/p2', { estado: 'aceptada' }), link(sol, leo, 'p2')]));

  await expect('coach no se pone el sello', false, commit(leo, [set(`coach_verificaciones/${leo.uid}`, { estado: 'verificado' })]));
  await expect('admin pone el sello', true, commit(boss, [set(`coach_verificaciones/${leo.uid}`, { estado: 'verificado' })]));
  await expect('coach no se verifica', false, commit(leo, [patch(`users/${leo.uid}`, { estado_verificacion: 'verificado' })]));

  const consent = `users/${ana.uid}/consentimientos/c1`;
  await expect('crear permiso', true, commit(ana, [stamped(consent, { tipo: 'medidas', otorgado: true }, 'fecha')]));
  await expect('permiso sin fecha del servidor', false, commit(ana, [set(`users/${ana.uid}/consentimientos/c2`, { tipo: 'x', fecha: 1 })]));
  await expect('el permiso no se edita', false, commit(ana, [patch(consent, { otorgado: false })]));
  await expect('el permiso no se borra', false, commit(ana, [remove(consent)]));
  // Cuestionario del alumno: permiso y dato de salud en el mismo lote.
  await expect('permiso y molestia juntos', true, commit(ana, [
    stamped(`users/${ana.uid}/consentimientos/s1`, { tipo: 'salud', otorgado: true }, 'fecha'),
    set(`users/${ana.uid}/private/salud`, { nota: 'x' })]));
  await expect('admin no escribe medidas', false, commit(boss, [set(`users/${ana.uid}/private/medidas`, { a: 'b' })]));
  await expect('admin no borra medidas', false, commit(boss, [remove(`users/${ana.uid}/private/medidas`)]));
  await expect('ajeno no escribe molestias', false, commit(leo, [set(`users/${ana.uid}/private/salud`, { nota: 'y' })]));
  await expect('retirar permiso y borrar', true, commit(ana, [
    remove(`users/${ana.uid}/private/salud`),
    stamped(`users/${ana.uid}/consentimientos/s2`, { tipo: 'salud', otorgado: false }, 'fecha')]));
  await expect('respuesta saltada queda vacía', true, commit(ana, [patch(`student_profiles/${ana.uid}`, { user_id: ana.uid, nivel_experiencia: null, antiguedad: '' })]));
  await expect('ajeno no toca el perfil', false, commit(sol, [patch(`student_profiles/${ana.uid}`, { objetivo: 'z' })]));
  await expect('ajeno no lee permisos', false, read(sol, consent));

  await expect('coach lista alumnos', true, read(leo, 'student_profiles'));
  await expect('alumno lee su perfil', true, read(ana, `student_profiles/${ana.uid}`));
  if (strict) {
    await expect('alumno no lista alumnos', false, read(ana, 'student_profiles'));
    await expect('alumno no lee otro perfil', false, read(ana, `student_profiles/${sol.uid}`));
    await expect('users no admite correo', false, commit(ana, [patch(`users/${ana.uid}`, { email: 'x@y.co' })]));
    const noAge = await account('sin-edad@ejemplo.test');
    await expect('sin año no hay perfil', false, commit(noAge, [set(`student_profiles/${noAge.uid}`, { user_id: noAge.uid })]));
    await expect('sin año no hay solicitud', false, commit(noAge, [set('open_requests/r1', { alumno_id: noAge.uid })]));
  } else {
    const old = await account('antiguo@ejemplo.test');
    await expect('documento antiguo sigue valiendo', true,
      commit(old, [set(`users/${old.uid}`, { ...profile('alumno'), email: old.email, edad: 25 })]));
    await expect('y se puede editar', true, commit(old, [patch(`users/${old.uid}`, { nombre: 'Nuevo' })]));
  }

  // ---- Contraoferta ----
  const eva = await account('eva@ejemplo.test');
  const max = await account('max@ejemplo.test');
  await expect('registro de alumna para contraoferta', true, commit(eva, registration(eva, 'alumno')));
  await expect('registro de coach para contraoferta', true, commit(max, registration(max, 'coach')));
  const create = (label, allowed, id, extra) =>
    expect(label, allowed, commit(max, [set(`connection_proposals/${id}`, offer(max, eva, 'coach_a_alumno', extra))]));
  await create('no nace con el turno de quien envía', false, 'n1', { turno_de: max.uid });
  await create('no nace con contraofertas', false, 'n2', { contraofertaron: [eva.uid] });
  await create('no nace con precio anterior', false, 'n3', { precio_anterior: 1 });
  await create('nace con turno del receptor', true, 'q1', { turno_de: eva.uid, contraofertaron: [] });

  const q1 = 'connection_proposals/q1';
  const old = [60000, 'LUN'];
  const answer = (user, path, estado) => commit(user, [patch(path, { estado })]);
  await expect('quien envió no acepta lo propio', false, answer(max, q1, 'aceptada'));
  await expect('quien envió no rechaza lo propio', false, answer(max, q1, 'rechazada'));
  await expect('sin turno no se contraoferta', false, commit(max, [counter(q1, max, eva, [], old, [70000, 'LUN'])]));
  await expect('un tercero no contraoferta', false, commit(sol, [counter(q1, sol, max, [], old, [50000, 'LUN'])]));
  const bad = (label, next, extra, user = eva, other = max) =>
    expect(label, false, commit(user, [counter(q1, user, other, [], old, next, extra)]));
  await bad('contraoferta sin cambiar nada', old);
  await bad('contraoferta que toca el mensaje', [50000, 'LUN'], { mensaje: 'otro' });
  await bad('contraoferta que toca el emisor', [50000, 'LUN'], { emisor_id: eva.uid });
  await bad('contraoferta que además acepta', [50000, 'LUN'], { estado: 'aceptada' });
  await bad('contraoferta que no pasa el turno', [50000, 'LUN'], { turno_de: eva.uid });
  await bad('contraoferta que no se anota', [50000, 'LUN'], { contraofertaron: [] });
  await bad('contraoferta que anota a otro', [50000, 'LUN'], { contraofertaron: [max.uid] });
  await bad('contraoferta que falsea el precio anterior', [50000, 'LUN'], { precio_anterior: 10 });
  await bad('contraoferta que falsea el horario anterior', [50000, 'LUN'], { horario_anterior: 'MAR' });
  await bad('contraoferta a precio cero', [0, 'LUN']);
  await bad('contraoferta sin horario', [50000, '']);
  await expect('el receptor contraoferta', true, commit(eva, [counter(q1, eva, max, [], old, [50000, 'LUN'])]));
  await expect('tras contraofertar ya no acepta', false, answer(eva, q1, 'aceptada'));
  await expect('segunda contraoferta sin turno', false, commit(eva, [counter(q1, eva, max, [eva], [50000, 'LUN'], [40000, 'LUN'])]));
  await expect('aceptar no cambia el precio', false, commit(max, [patch(q1, { estado: 'aceptada', oferta_tarifa_cop: 90000 })]));
  await expect('la otra persona responde con otra', true,
    commit(max, [counter(q1, max, eva, [eva], [50000, 'LUN'], [55000, 'MIE'])]));
  await expect('segunda contraoferta de la misma persona', false,
    commit(eva, [counter(q1, eva, max, [eva, max], [55000, 'MIE'], [45000, 'MIE'])]));
  await expect('tampoco sin anotarse dos veces', false,
    commit(eva, [counter(q1, eva, max, [max], [55000, 'MIE'], [45000, 'MIE'])]));
  await expect('quien ya no tiene turno no acepta', false, answer(max, q1, 'aceptada'));
  await expect('quien tiene el turno acepta y vincula', true,
    commit(eva, [patch(q1, { estado: 'aceptada' }), link(eva, max, 'q1')]));
  await expect('respondida no se contraoferta', false,
    commit(eva, [counter(q1, eva, max, [], [55000, 'MIE'], [1000, 'MIE'])]));

  // La clase diagnóstica viaja copiada en la propuesta: la contraoferta la conserva y no la cambia.
  const d1 = 'connection_proposals/d1';
  const clase = { duracion_min: 45, precio_cop: 20000 };
  await create('propuesta con clase diagnóstica', true, 'd1', { clase_diagnostica: clase });
  await expect('contraoferta que cambia la clase diagnóstica', false,
    commit(eva, [counter(d1, eva, max, [], old, [50000, 'LUN'], { clase_diagnostica: { ...clase, precio_cop: 0 } })]));
  await expect('contraoferta de propuesta con clase diagnóstica', true,
    commit(eva, [counter(d1, eva, max, [], old, [50000, 'LUN'])]));
  const kept = await read(eva, d1);
  await expect('la contraoferta conserva la clase diagnóstica', true, Promise.resolve({
    status: kept.body?.fields?.clase_diagnostica?.mapValue?.fields?.precio_cop?.integerValue === '20000' ? 200 : 403,
  }));

  // El coach en borrador no propone, diga lo que diga el tipo, pero responde lo que ya tenía.
  const bea = await account('bea@ejemplo.test');
  await expect('registro de coach en borrador', true, commit(bea, registration(bea, 'coach')));
  const publication = (estado) => commit(bea, [patch(`coach_profiles/${bea.uid}`, { estado_publicacion: estado })]);
  const propose = (label, allowed, id, user, other, tipo) =>
    expect(label, allowed, commit(user, [set(`connection_proposals/${id}`, offer(user, other, tipo))]));
  await propose('sin estado_publicacion propone', true, 'b0', bea, eva, 'coach_a_alumno');
  await expect('el coach pasa a borrador', true, publication('borrador'));
  await propose('en borrador no propone', false, 'b1', bea, eva, 'coach_a_alumno');
  await propose('en borrador no propone falseando el tipo', false, 'b2', bea, eva, 'alumno_a_coach');
  await propose('un alumno propone a un coach en borrador', true, 'b3', eva, bea, 'alumno_a_coach');
  await expect('en borrador contraoferta lo que tenía', true,
    commit(bea, [counter('connection_proposals/b3', bea, eva, [], [60000, 'LUN'], [70000, 'LUN'])]));
  await propose('un alumno vuelve a proponer', true, 'b4', eva, bea, 'alumno_a_coach');
  await expect('en borrador acepta lo que tenía', true, commit(bea, [patch('connection_proposals/b4', { estado: 'aceptada' })]));
  await expect('el coach publica', true, publication('publicado'));
  await propose('publicado ya propone', true, 'b5', bea, eva, 'coach_a_alumno');

  // Acepta quien había enviado: el vínculo es suyo.
  const eli = await account('eli@ejemplo.test');
  const nico = await account('nico@ejemplo.test');
  await expect('registro de alumno (turno)', true, commit(eli, registration(eli, 'alumno')));
  await expect('registro de coach (turno)', true, commit(nico, registration(nico, 'coach')));
  // Sin turno_de ni contraofertaron: como las propuestas viejas.
  const q2 = 'connection_proposals/q2';
  await expect('propuesta vieja', true, commit(eli, [set(q2, offer(eli, nico, 'alumno_a_coach'))]));
  await expect('vieja: quien envió no acepta', false, answer(eli, q2, 'aceptada'));
  await expect('vieja: el receptor contraoferta', true, commit(nico, [counter(q2, nico, eli, [], old, [60000, 'VIE'])]));
  await expect('quien envió acepta la contraoferta', true, answer(eli, q2, 'aceptada'));
  await expect('quien perdió el turno no crea el vínculo', false, commit(nico, [link(eli, nico, 'q2')]));
  await expect('quien aceptó sí crea el vínculo', true, commit(eli, [link(eli, nico, 'q2')]));
  const q3 = 'connection_proposals/q3';
  await expect('otra propuesta vieja', true, commit(leo, [set(q3, offer(leo, eli, 'coach_a_alumno'))]));
  await expect('vieja: el receptor acepta', true, answer(eli, q3, 'aceptada'));

  // ---- Ya no entrenamos ----
  const end = (path, user, extra = {}) =>
    ({ ...patch(path, { terminada_por: user.uid, ...extra }), updateTransforms: [{ fieldPath: 'terminada_en', setToServerValue: 'REQUEST_TIME' }] });
  const eliMax = `vinculos/${eli.uid}_${nico.uid}`;
  await create('no nace terminada', false, 'n4', { terminada_por: eva.uid });
  await expect('con el entrenamiento vigente el vínculo no se borra', false, commit(eli, [remove(eliMax)]));
  await expect('un tercero no termina', false, commit(sol, [end(q2, sol)]));
  await expect('nadie termina a nombre del otro', false, commit(eli, [end(q2, nico)]));
  await expect('terminar no toca el precio', false, commit(eli, [end(q2, eli, { oferta_tarifa_cop: 1 })]));
  await expect('terminar no cambia el estado', false, commit(eli, [end(q2, eli, { estado: 'rechazada' })]));
  await expect('la fecha la pone el servidor', false, commit(eli, [patch(q2, { terminada_por: eli.uid, terminada_en: 1 })]));
  await create('propuesta pendiente para terminar', true, 'q4', {});
  await expect('una pendiente no se termina', false, commit(eva, [end('connection_proposals/q4', eva)]));
  await expect('un tercero no borra el vínculo al terminar', false, commit(sol, [end(q2, sol), remove(eliMax)]));
  await expect('uno de los dos termina y borra el vínculo', true, commit(nico, [end(q2, nico), remove(eliMax)]));
  await expect('terminada no se termina otra vez', false, commit(eli, [end(q2, eli)]));
  await expect('terminada no recrea el vínculo', false, commit(eli, [link(eli, nico, 'q2')]));
  await expect('sin vínculo ya no ve el contacto (alumno)', false, read(eli, `users/${nico.uid}/private/contacto`));
  await expect('sin vínculo ya no ve el contacto (coach)', false, read(nico, `users/${eli.uid}/private/contacto`));
  // Volver a empezar: otra propuesta aceptada abre el vínculo otra vez.
  const q5 = 'connection_proposals/q5';
  await expect('se puede volver a proponer', true, commit(eli, [set(q5, offer(eli, nico, 'alumno_a_coach'))]));
  await expect('y volver a vincular', true, commit(nico, [patch(q5, { estado: 'aceptada' }), link(eli, nico, 'q5')]));
  await expect('el vínculo nuevo no se borra por la terminada vieja', false, commit(eli, [remove(eliMax)]));

  // ---- Pausa ----
  const dan = await account('dan@ejemplo.test');
  const pia = await account('pia@ejemplo.test');
  await expect('nadie nace en pausa', false, commit(dan, [set(`users/${dan.uid}`, { ...profile('coach'), pausado: true })]));
  await expect('registro de coach (pausa)', true, commit(dan, registration(dan, 'coach')));
  await expect('registro de alumna (pausa)', true, commit(pia, registration(pia, 'alumno')));
  const danDoc = `users/${dan.uid}`;
  const dropPause = { ...set(danDoc, {}), updateMask: { fieldPaths: ['pausado'] } };
  await expect('el dueño no se pone en pausa', false, commit(dan, [patch(danDoc, { pausado: true })]));
  await expect('otro no pone en pausa', false, commit(pia, [patch(danDoc, { pausado: true })]));

  const say = (label, allowed, user, id, from, to, tipo) =>
    expect(label, allowed, commit(user, [set(`connection_proposals/${id}`, offer(from, to, tipo))]));
  await say('propuesta antes de la pausa (vínculo)', true, pia, 'z1', pia, dan, 'alumno_a_coach');
  await say('propuesta antes de la pausa (contraoferta)', true, pia, 'z2', pia, dan, 'alumno_a_coach');
  await say('propuesta antes de la pausa (rechazo)', true, pia, 'z3', pia, dan, 'alumno_a_coach');
  await expect('vínculo antes de la pausa', true,
    commit(dan, [patch('connection_proposals/z1', { estado: 'aceptada' }), link(pia, dan, 'z1')]));

  await expect('admin pone en pausa al coach', true, commit(boss, [patch(danDoc, { pausado: true })]));
  await expect('en pausa edita su perfil', true, commit(dan, [patch(danDoc, { nombre: 'Dan' })]));
  await expect('en pausa edita su perfil de coach', true, commit(dan, [patch(`coach_profiles/${dan.uid}`, { user_id: dan.uid, metodologia: 'x' })]));
  await expect('en pausa no se la quita', false, commit(dan, [patch(danDoc, { pausado: false })]));
  await expect('en pausa no borra el campo', false, commit(dan, [dropPause]));
  await expect('en pausa no lo pierde al reescribir su perfil', false, commit(dan, [set(danDoc, profile('coach'))]));
  await say('en pausa no propone', false, dan, 'z4', dan, pia, 'coach_a_alumno');
  await say('en pausa no propone falseando el tipo', false, dan, 'z5', dan, pia, 'alumno_a_coach');
  await say('a quien está en pausa no se le propone', false, pia, 'z6', pia, dan, 'alumno_a_coach');
  await say('ni falseando el tipo', false, pia, 'z7', pia, dan, 'coach_a_alumno');
  await expect('su alumno sigue viendo el contacto', true, read(pia, `users/${dan.uid}/private/contacto`));
  await expect('en pausa contraoferta', true,
    commit(dan, [counter('connection_proposals/z2', dan, pia, [], old, [70000, 'LUN'])]));
  await expect('en pausa responde', true, answer(dan, 'connection_proposals/z3', 'rechazada'));
  await expect('en pausa termina', true,
    commit(dan, [end('connection_proposals/z1', dan), remove(`vinculos/${pia.uid}_${dan.uid}`)]));

  await expect('admin quita la pausa', true, commit(boss, [patch(danDoc, { pausado: false })]));
  await say('sin pausa vuelve a proponer', true, dan, 'z8', dan, pia, 'coach_a_alumno');
  await say('y le vuelven a proponer', true, pia, 'z9', pia, dan, 'alumno_a_coach');
  await expect('admin pone en pausa a la alumna', true, commit(boss, [patch(`users/${pia.uid}`, { pausado: true })]));
  await say('alumna en pausa no propone', false, pia, 'z10', pia, dan, 'alumno_a_coach');
  await say('a alumna en pausa no se le propone', false, dan, 'z11', dan, pia, 'coach_a_alumno');

  // ---- Rechazado ----
  const rex = await account('rex@ejemplo.test');
  const uma = await account('uma@ejemplo.test');
  await expect('registro de coach (rechazo)', true, commit(rex, registration(rex, 'coach')));
  await expect('registro de alumna (rechazo)', true, commit(uma, registration(uma, 'alumno')));
  await say('pendiente propone', true, rex, 'y1', rex, uma, 'coach_a_alumno');
  await say('a un pendiente se le propone', true, uma, 'y2', uma, rex, 'alumno_a_coach');
  await say('otra antes del rechazo (vínculo)', true, uma, 'y3', uma, rex, 'alumno_a_coach');
  await say('otra antes del rechazo (contraoferta)', true, uma, 'y4', uma, rex, 'alumno_a_coach');
  await expect('vínculo antes del rechazo', true,
    commit(rex, [patch('connection_proposals/y3', { estado: 'aceptada' }), link(uma, rex, 'y3')]));
  await expect('admin rechaza al coach', true, commit(boss, [patch(`users/${rex.uid}`, { estado_verificacion: 'rechazado' })]));
  await say('rechazado no propone', false, rex, 'y5', rex, uma, 'coach_a_alumno');
  await say('rechazado no propone falseando el tipo', false, rex, 'y6', rex, uma, 'alumno_a_coach');
  await say('a un rechazado no se le propone', false, uma, 'y7', uma, rex, 'alumno_a_coach');
  await expect('rechazado contraoferta lo que ya tenía', true,
    commit(rex, [counter('connection_proposals/y4', rex, uma, [], old, [70000, 'LUN'])]));
  await expect('rechazado responde', true, answer(rex, 'connection_proposals/y2', 'rechazada'));
  await expect('su alumna sigue viendo el contacto', true, read(uma, `users/${rex.uid}/private/contacto`));
  await expect('rechazado termina', true,
    commit(rex, [end('connection_proposals/y3', rex), remove(`vinculos/${uma.uid}_${rex.uid}`)]));

  // ---- Reportes ----
  const report = (user, id, value) => commit(user, [stamped(`reportes/${id}`, value, 'creado_en')]);
  const bug = (extra = {}) =>
    ({ tipo: 'app', motivo: 'se_cerro', detalle: 'x', reportado_por: pia.uid, estado: 'abierto', ...extra });
  const claim = (extra = {}) =>
    bug({ tipo: 'coach', motivo: 'no_llego', coach_id: dan.uid, propuesta_id: 'z9', zona_id: 'med-belen', ...extra });
  const make = (label, allowed, id, value, user = pia) => expect(label, allowed, report(user, id, value));

  for (const motivo of ['se_cerro', 'no_carga', 'otra']) await make(`reporte de app ${motivo}`, true, `a_${motivo}`, bug({ motivo }));
  await make('reporte con todas las claves', true, 'a_todo', bug({ zona_id: 'med-belen', pantalla: 'explorar', version: '1.0' }));
  await make('detalle de 500', true, 'a_500', bug({ detalle: 'x'.repeat(500) }));
  for (const campo of ['zona_id', 'pantalla', 'version']) {
    await make(`${campo} de 60`, true, `l_${campo}`, bug({ [campo]: 'x'.repeat(60) }));
    await make(`${campo} de 61`, false, `l1_${campo}`, bug({ [campo]: 'x'.repeat(61) }));
    await make(`${campo} número`, false, `l2_${campo}`, bug({ [campo]: 5 }));
    await make(`${campo} lista`, false, `l3_${campo}`, bug({ [campo]: ['x'] }));
  }
  await make('detalle de 501', false, 'm1', bug({ detalle: 'x'.repeat(501) }));
  await make('detalle que no es texto', false, 'm2', bug({ detalle: 5 }));
  await make('a nombre de otro', false, 'm3', bug({ reportado_por: dan.uid }));
  await make('no nace resuelto', false, 'm4', bug({ estado: 'resuelto' }));
  await expect('la fecha del reporte la pone el servidor', false, commit(pia, [set('reportes/m5', bug({ creado_en: 1 }))]));
  await expect('sin fecha no entra', false, commit(pia, [set('reportes/m6', bug())]));
  await make('clave de más', false, 'm7', bug({ resuelto_en: 1 }));
  await make('tipo desconocido', false, 'm8', bug({ tipo: 'otro' }));
  await make('app con motivo de coach', false, 'm9', bug({ motivo: 'no_llego' }));
  await make('app con coach_id', false, 'm10', bug({ coach_id: dan.uid }));

  for (const motivo of ['no_llego', 'cobro_distinto', 'mal_trato', 'perfil_falso']) {
    await make(`reporte de coach ${motivo}`, true, `c_${motivo}`, claim({ motivo }));
  }
  await make('propuesta que envió el coach', true, 'c_recibida', claim({ propuesta_id: 'z8' }));
  await make('coach con motivo de app', false, 'n10', claim({ motivo: 'se_cerro' }));
  const sinPropuesta = claim(); delete sinPropuesta.propuesta_id;
  await make('coach sin propuesta', false, 'n11', sinPropuesta);
  const sinCoach = claim(); delete sinCoach.coach_id;
  await make('coach sin coach_id', false, 'n12', sinCoach);
  await make('propuesta que no existe', false, 'n13', claim({ propuesta_id: 'nada' }));
  await make('propuesta de otros', false, 'n14', claim({ propuesta_id: 'p1' }));
  await make('coach que no es el de la propuesta', false, 'n15', claim({ coach_id: leo.uid }));
  await make('el coach no reporta como alumno', false, 'n16', claim({ reportado_por: dan.uid, coach_id: pia.uid }), dan);

  const r1 = 'reportes/c_no_llego';
  await expect('quien reporta lo lee', true, read(pia, r1));
  await expect('admin lee el reporte', true, read(boss, r1));
  await expect('admin lista los reportes', true, read(boss, 'reportes'));
  await expect('el coach reportado no lo lee', false, read(dan, r1));
  await expect('el coach reportado no lista', false, read(dan, 'reportes'));
  await expect('un tercero no lo lee', false, read(sol, r1));

  const blank = { reportado_por: '', detalle: '', zona_id: '' };
  await expect('dueño no cambia el estado', false, commit(pia, [patch(r1, { estado: 'resuelto' })]));
  await expect('dueño no borra solo el detalle', false, commit(pia, [patch(r1, { detalle: '' })]));
  await expect('dueño no deja la zona', false, commit(pia, [patch(r1, { reportado_por: '', detalle: '' })]));
  await expect('dueño no cambia el detalle', false, commit(pia, [patch(r1, { ...blank, detalle: 'otro' })]));
  await expect('dueño no toca nada más al desligarse', false, commit(pia, [patch(r1, { ...blank, motivo: 'mal_trato' })]));
  await expect('el coach no lo desliga', false, commit(dan, [patch(r1, blank)]));
  await expect('un tercero no lo desliga', false, commit(sol, [patch(r1, blank)]));
  await expect('admin lo pasa a en_arreglo', true, commit(boss, [patch(r1, { estado: 'en_arreglo' })]));
  await expect('admin lo resuelve', true, commit(boss, [patch(r1, { estado: 'resuelto', resuelto_en: 1 })]));
  await expect('admin lo reabre', true, commit(boss, [patch(r1, { estado: 'abierto' })]));
  await expect('estado desconocido', false, commit(boss, [patch(r1, { estado: 'cerrado' })]));
  await expect('admin no toca el detalle', false, commit(boss, [patch(r1, { detalle: '' })]));
  await expect('el coach no cambia el estado', false, commit(dan, [patch(r1, { estado: 'resuelto' })]));
  for (const [who, user] of [['dueño', pia], ['admin', boss], ['coach', dan]]) {
    await expect(`${who} no borra el reporte`, false, commit(user, [remove(r1)]));
  }
  await expect('dueño se desliga', true, commit(pia, [patch(r1, blank)]));
  await expect('ya desligado no lo lee', false, read(pia, r1));

  const mine = `users/${ana.uid}`;
  await expect('ajeno no borra mi cuenta', false, commit(sol, [remove(mine)]));
  await expect('eliminar mi cuenta', true, commit(ana, [
    remove(`student_profiles/${ana.uid}`),
    ...['contacto', 'cuerpo', 'ubicacion', 'onboarding', 'avisos', 'salud', 'medidas'].map((n) => remove(`${mine}/private/${n}`)),
    remove(mine),
  ]));
  await expect('suspendido no borra su cuenta', true, commit(boss, [patch(`users/${sol.uid}`, { activo: false })]));
  await expect('suspendido no borra su cuenta', false, commit(sol, [remove(`users/${sol.uid}`)]));
}

await suite('firestore.rules', false);
await suite('firestore.estrictas.rules', true);
console.log(`${total - failures}/${total} comprobaciones correctas`);
process.exit(failures ? 1 : 0);
