package kr.honestinvestigator.ai;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import kr.honestinvestigator.ai.VoiceRequest.Turn;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;

/**
 * Spring AI(OpenAI 호환 Chat Completions)로 인물을 연기한다. BAZE 게이트웨이의 OpenAI 호환 주소에 연결하면
 * GPT, Gemini, Qwen 등 다른 회사 모델도 모델 이름만 바꿔 쓸 수 있다.
 * 프롬프트, 응답 형식, id 검증은 {@link ClaudeVoice}와 같다.
 */
public final class SpringAiVoice implements NpcVoice {

    private final OpenAiChatModel chat;
    private final String model;
    private final boolean structuredOutput;

    public SpringAiVoice(String baseUrl, String apiKey, String model, boolean structuredOutput) {
        this.chat = OpenAiChatModel.builder()
                .options(OpenAiChatOptions.builder().baseUrl(baseUrl).apiKey(apiKey).model(model).build())
                .build();
        this.model = model;
        this.structuredOutput = structuredOutput;
    }

    @Override
    public boolean available() {
        return true;
    }

    @Override
    public VoiceReply reply(VoiceRequest request) {
        Set<String> allowed = ReplyFormat.allowed(request);
        OpenAiChatOptions.Builder options = OpenAiChatOptions.builder().model(model);
        if (structuredOutput) {
            options.responseFormat(OpenAiChatModel.ResponseFormat.builder()
                    .type(OpenAiChatModel.ResponseFormat.Type.JSON_SCHEMA)
                    .jsonSchema(ReplyFormat.schemaJson(allowed))
                    .strict(true)
                    .build());
        }
        List<Message> messages = new ArrayList<>();
        messages.add(new SystemMessage(PromptBuilder.system(request)));
        for (Turn t : PromptBuilder.messages(request)) {
            messages.add(t.detective() ? new UserMessage(t.text()) : new AssistantMessage(t.text()));
        }
        String text;
        try {
            ChatResponse response = chat.call(new Prompt(messages, options.build()));
            text = response.getResult().getOutput().getText();
        } catch (RuntimeException e) {
            throw new VoiceException("OpenAI 호환 호출 실패: " + e.getMessage(), e);
        }
        if (text == null) {
            throw new VoiceException("AI 응답이 비었다");
        }
        return ReplyFormat.parse(text, allowed);
    }
}
