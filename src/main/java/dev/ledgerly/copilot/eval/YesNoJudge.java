package dev.ledgerly.copilot.eval;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;

import java.util.Locale;

/**
 * LLM-as-judge helper. Spring AI's RelevancyEvaluator and FactCheckingEvaluator
 * require the model to reply with exactly "yes" or "no". Local 3B models often
 * add punctuation or a short sentence, which those parsers score as a failure.
 * This judge uses the same yes/no questions and accepts a leading yes/no token.
 */
public class YesNoJudge {

    private final ChatClient chatClient;

    public YesNoJudge(ChatModel chatModel) {
        this.chatClient = ChatClient.builder(chatModel).build();
    }

    public Verdict relevant(String question, String context, String answer) {
        String prompt = """
                Your task is to evaluate if the response for the query is in line with the context information provided.
                You have two options to answer. Either YES or NO.
                Answer YES if the response for the query is in line with the context information, otherwise NO.
                Reply with YES or NO only.

                Query:
                %s

                Response:
                %s

                Context:
                %s
                """.formatted(question, answer, context);
        return ask(prompt);
    }

    public Verdict faithful(String context, String answer) {
        String prompt = """
                Evaluate whether or not the following claim is supported by the provided document.
                Respond with YES if the claim is supported, or NO if it is not.
                Reply with YES or NO only.

                Document:
                %s

                Claim:
                %s
                """.formatted(context, answer);
        return ask(prompt);
    }

    private Verdict ask(String prompt) {
        String raw = chatClient.prompt().user(prompt).call().content();
        return new Verdict(parseYes(raw), raw == null ? "" : raw.trim());
    }

    static boolean parseYes(String raw) {
        if (raw == null) {
            return false;
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z\\s]", " ").trim();
        if (normalized.isEmpty()) {
            return false;
        }
        String first = normalized.split("\\s+")[0];
        return "yes".equals(first);
    }

    public record Verdict(boolean pass, String raw) {
    }
}
