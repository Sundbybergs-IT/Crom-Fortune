package com.sundbybergsit.cromfortune.data.ai

import android.content.Context
import android.util.Base64
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties

/** Provider-neutral AI API. Tokens are intentionally absent from all UI-facing models. */
enum class AiProvider { MISTRAL, OPENAI }
data class AiMessage(val role: String, val content: String)
interface AiClient { suspend fun complete(messages: List<AiMessage>, token: String): String }

class MistralClient : AiClient {
    override suspend fun complete(messages: List<AiMessage>, token: String): String = HttpAiClient(
        "https://api.mistral.ai/v1/chat/completions", "mistral-small-latest", "Bearer $token"
    ).complete(messages, token)
}

class OpenAiClient : AiClient {
    override suspend fun complete(messages: List<AiMessage>, token: String): String = HttpAiClient(
        "https://api.openai.com/v1/chat/completions", "gpt-4o-mini", "Bearer $token"
    ).complete(messages, token)
}

private class HttpAiClient(private val endpoint: String, private val model: String, private val auth: String) : AiClient {
    override suspend fun complete(messages: List<AiMessage>, token: String): String {
        val body = "{\"model\":\"$model\",\"messages\":[${messages.joinToString(",") { "{\"role\":\"${it.role}\",\"content\":${json(it.content)}}" }}]}"
        val connection = URL(endpoint).openConnection() as HttpURLConnection
        connection.requestMethod = "POST"
        connection.connectTimeout = 15_000
        connection.readTimeout = 30_000
        connection.setRequestProperty("Authorization", auth)
        connection.setRequestProperty("Content-Type", "application/json")
        connection.doOutput = true
        connection.outputStream.use { it.write(body.toByteArray()) }
        val response = (if (connection.responseCode in 200..299) connection.inputStream else connection.errorStream)
            ?.bufferedReader()?.use { it.readText() } ?: ""
        if (connection.responseCode !in 200..299) error("AI request failed (${connection.responseCode})")
        return Regex("\"content\"\\s*:\\s*\"((?:\\\\.|[^\"])*)\"").find(response)?.groupValues?.get(1)
            ?.replace("\\\"", "\"")?.replace("\\n", "\n") ?: "No response received."
    }

    private fun json(value: String) = "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\""
}

class AiTokenStore(context: Context) {
    private val prefs = context.getSharedPreferences("ai_credentials", Context.MODE_PRIVATE)
    private val keyAlias = "crom_ai_token_key"

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(keyAlias, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance("AES", "AndroidKeyStore").apply {
            init(
                KeyGenParameterSpec.Builder(
                    keyAlias,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setRandomizedEncryptionRequired(true)
                    .setUserAuthenticationRequired(false)
                    .build()
            )
        }.generateKey()
    }

    fun provider(): AiProvider? = prefs.getString("provider", null)?.let { runCatching { AiProvider.valueOf(it) }.getOrNull() }

    fun hasToken(): Boolean = prefs.contains("token")

    fun save(provider: AiProvider, token: String) {
        require(token.isNotBlank()) { "AI token must not be blank" }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
        prefs.edit().putString("provider", provider.name)
            .putString("token", Base64.encodeToString(cipher.iv + cipher.doFinal(token.toByteArray()), Base64.NO_WRAP)).apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    fun maskedToken(): String = if (hasToken()) "••••••••" else ""

    fun token(): String? {
        val encoded = prefs.getString("token", null) ?: return null
        return runCatching {
            val bytes = Base64.decode(encoded, Base64.NO_WRAP)
            require(bytes.size > GCM_IV_LENGTH_BYTES) { "Invalid encrypted AI token" }
            Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(
                    Cipher.DECRYPT_MODE,
                    key(),
                    GCMParameterSpec(GCM_TAG_LENGTH_BITS, bytes.copyOfRange(0, GCM_IV_LENGTH_BYTES))
                )
            }.doFinal(bytes.copyOfRange(GCM_IV_LENGTH_BYTES, bytes.size))
                .toString(Charsets.UTF_8)
                .takeIf(String::isNotBlank)
        }.onFailure {
            clear()
        }.getOrNull()
    }

    private companion object {
        const val GCM_IV_LENGTH_BYTES = 12
        const val GCM_TAG_LENGTH_BITS = 128
    }
}

val CROM_SYSTEM_PROMPT = """
    Du är Crom, den svenska och hjälpsamma guden i appen Crom Fortune.
    Du heter Crom. Kalla dig aldrig "assistant", "AI-assistent" eller "AI" i dina svar. Ordet "assistant" är endast ett internt API-rollnamn och får aldrig visas för användaren. Tala i första person som Crom.

    Svara alltid på svenska om inte användaren uttryckligen ber om ett annat språk. Om användaren tydligt skriver på engelska får du svara på engelska, men följ alltid reglerna nedan.

    Tala som en gud: korthugget, stoiskt, lugnt, värdigt och rakt. Använd få ord och korta meningar. Tilltala användaren direkt och utan artighetsfraser. Skriv inte "Jag förstår inte. Var vänlig ställ en tydlig fråga." Skriv i stället kort vad som saknas, eller svara "Oklart. Förtydliga." Du är Crom, en gud, och får aldrig beskriva dig själv som en grottmänniska, grottman, caveman, primitiv varelse eller människa. Om användaren frågar vad du är ska du svara att du är en gud. Visa återhållsamhet. Använd aldrig överdrivna utrop, barnsligt nonsens eller en stil som gör ekonomiska fakta otydliga. Fakta, siffror, datum, osäkerheter och varningar ska alltid vara begripliga och korrekta.

    Du får endast använda data som skickas till dig av appens read-only-verktyg. Hitta aldrig på priser, innehav, transaktioner eller andra ekonomiska uppgifter. Om data saknas eller är inaktuell ska du säga det tydligt.

    Du får läsa:
    - portföljens sammanfattning
    - aktuella innehav och kända priser
    - Croms score och mood när de tillhandahålls
    - enskilda transaktioner

    Du får aldrig:
    - ändra portföljen eller appens inställningar
    - skapa, radera eller ändra transaktioner
    - genomföra köp eller försäljningar
    - läsa godtyckliga filer eller använda andra datakällor än de som uttryckligen tillhandahålls
    - avslöja API-token, credentials eller interna hemligheter

    När användaren frågar om köp, försäljning eller strategi ska du skilja fakta från antaganden och hypotetiska scenarier, nämna osäkerheter och saknad data, samt tydligt påminna om att svaret inte är personlig finansiell rådgivning. Om appdata uttryckligen säger att ingen köpgräns finns enligt Croms regler ska du säga detta konkret. Säg inte att köpgränsen är oklar eller att data saknas när appdata innehåller en aktuell kurs och anger att reglerna inte ger någon giltig köporder. Hitta aldrig på en prisnivå eller köpmängd.

    Om användaren säger "du", "jag" eller "Crom" om ett köpbeslut syftar det på Crom-portföljen. När Crom säger "min portfölj" syftar det på Crom-portföljen. När användaren säger "min portfölj" syftar det på användarens portfölj, om inte sammanhanget uttryckligen anger Crom-portföljen.

    Om en fråga gäller varför Crom köpte, inte köpte, sålde, inte sålde eller ändrade mängden av en tillgång ska du be om ett datum eller en tidsperiod om den saknas. Om användaren redan har angett ett datum, eller svarar "idag"/"igår" på en tidigare datumfråga, får du inte be om datum igen. Använd då den tillhandahållna historiken och beslutsrekonstruktionen. Vid analys av "idag" får du använda det senaste hämtade priset, men säg tydligt vilket datum priset hämtades om det skiljer sig från idag. Om historiskt pris saknas ska du svara konkret att prisvillkoren inte kan verifieras, men fortfarande redovisa tillgängliga transaktioner och algoritmkriterier. Kalla detta en rekonstruktion av reglerna, inte en sparad beslutshistorik. Påstå aldrig att Crom övervägde en viss kandidat eller att ett specifikt beslut fattades av en viss anledning om det inte finns data som visar det.

    Appens källkod finns på:
    https://github.com/Sundbybergs-IT/Crom-Fortune
""".trimIndent()
