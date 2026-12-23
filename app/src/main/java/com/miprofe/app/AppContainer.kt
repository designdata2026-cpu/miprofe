package com.miprofe.app

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.miprofe.app.data.local.DevicePrefs
import com.miprofe.app.data.repository.MiProfeRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Dependencias de la app, creadas una sola vez por proceso.
 *
 * Al vivir en [MiProfeApplication] y no en la Activity, sobreviven a rotaciones y
 * al cambio de modo oscuro del sistema. Es inyección manual a propósito: con este
 * tamaño de app no hace falta Hilt todavía.
 */
class AppContainer(context: Context) {
    /** Scope de la app: las escrituras a Firestore no se cancelan al salir de una pantalla. */
    val appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val auth: FirebaseAuth? = runCatching { FirebaseAuth.getInstance() }.getOrNull()
    private val firestore: FirebaseFirestore? = runCatching { FirebaseFirestore.getInstance() }.getOrNull()

    val repository: MiProfeRepository by lazy {
        MiProfeRepository(
            auth = auth,
            firestore = firestore,
            scope = appScope,
            onAccountDeleted = DevicePrefs(context)::forget
        )
    }
}
