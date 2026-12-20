package id.lolos.cpns.ai

/**
 * Tutor "Kak Lolos": menyusun system prompt dari konteks soal lalu meneruskan
 * percakapan ke [AiClient] secara streaming.
 */
class TutorImpl(
    private val ai: AiClient,
    private val maxHistoryMessages: Int = 20,
) : Tutor {

    override suspend fun reply(
        context: TutorContext,
        history: List<ChatMessage>,
        userMessage: String,
        onDelta: (String) -> Unit,
    ): String {
        val text = userMessage.trim()
        if (text.isEmpty()) {
            throw AiException("Tulis pertanyaanmu terlebih dahulu.", AiException.Kind.CONFIG)
        }
        val messages = buildList {
            history
                .filter { it.content.isNotBlank() && it.role in VALID_ROLES }
                .takeLast(maxHistoryMessages)
                .forEach { add(it) }
            add(ChatMessage(ChatMessage.USER, text))
        }
        val request = AiRequest(
            system = Prompts.tutorSystem(context),
            messages = messages,
            json = false,
            maxOutputTokens = 4096,
        )
        return ai.stream(request, onDelta)
    }

    private companion object {
        val VALID_ROLES = setOf(ChatMessage.USER, ChatMessage.ASSISTANT)
    }
}
