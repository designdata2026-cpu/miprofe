package com.miprofe.app.data.ai

import com.miprofe.app.BuildConfig
import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.domain.model.CoachProfile
import com.miprofe.app.domain.model.StudentProfile
import com.miprofe.app.domain.model.User
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object GeminiAssistant {

    suspend fun suggestMatchInsight(
        studentUser: User,
        studentProfile: StudentProfile,
        coachUser: User,
        coachProfile: CoachProfile,
        distanceKm: Double
    ): Result<String> = withContext(Dispatchers.IO) {
        val apiKey = if (BuildConfig.DEBUG) BuildConfig.GEMINI_API_KEY else ""
        if (apiKey.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException(
                    if (BuildConfig.DEBUG) {
                        "Falta GEMINI_API_KEY en local.properties (solo desarrollo)."
                    } else {
                        "El asistente IA requiere un servicio backend seguro en producción."
                    }
                )
            )
        }

        val student = listOfNotNull(
            studentProfile.objetivo.takeIf { it.isNotBlank() }?.let { "objetivo ${GymCatalogs.objetivoLabel(it)}" },
            studentProfile.nivelExperiencia?.let { "nivel ${it.label}" },
            studentUser.ubicacionBase.barrio.takeIf { it.isNotBlank() }?.let { "zona $it" },
            studentProfile.presupuestoMaxCop?.let { "presupuesto $it COP" }
        ).joinToString()
        val prompt = """
            Eres el asistente técnico de Mi Profe (vertical exclusivo de Gimnasio en el Valle de Aburrá).
            Analiza en máximo 3 líneas en español por qué este coach encaja con el alumno (sin usar nombres personales):
            - Alumno: $student.
            - Coach: especialidades ${coachProfile.especialidades.joinToString { GymCatalogs.especialidadLabel(it) }}, experiencia ${coachProfile.anosExperiencia} años, tarifa presencial ${coachProfile.tarifas.sesionPresencialCop} COP, distancia ${"%.1f".format(distanceKm)} km.
            Sé directo, práctico y enfocado en entrenamiento de gimnasio.
        """.trimIndent()

        runCatching {
            val endpoint =
                "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent?key=$apiKey"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                connectTimeout = 10000
                readTimeout = 15000
                doOutput = true
            }

            val body = JSONObject().put(
                "contents",
                JSONArray().put(
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", prompt))
                    )
                )
            ).toString()

            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }

            val code = conn.responseCode
            val responseText = if (code in 200..299) {
                conn.inputStream.bufferedReader().readText()
            } else {
                val err = conn.errorStream?.bufferedReader()?.readText().orEmpty()
                throw IllegalStateException("Gemini HTTP $code: $err")
            }

            val json = JSONObject(responseText)
            json.getJSONArray("candidates")
                .getJSONObject(0)
                .getJSONObject("content")
                .getJSONArray("parts")
                .getJSONObject(0)
                .getString("text")
                .trim()
        }
    }
}
