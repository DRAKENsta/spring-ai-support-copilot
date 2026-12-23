package dev.ledgerly.copilot.triage;

import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Set;

@Component
public class TriageValidator {

    public static final Set<String> CATEGORIES = Set.of(
            "BILLING", "SUBSCRIPTION", "INVOICE", "PAYMENT", "TAX", "ACCOUNT", "TECHNICAL", "OTHER"
    );
    public static final Set<String> PRIORITIES = Set.of("LOW", "MEDIUM", "HIGH", "URGENT");
    public static final Set<String> SENTIMENTS = Set.of("POSITIVE", "NEUTRAL", "NEGATIVE", "ANGRY");
    public static final Set<String> TEAMS = Set.of(
            "BILLING_OPS", "PAYMENTS", "TAX", "CUSTOMER_SUCCESS", "ENGINEERING", "GENERAL_SUPPORT"
    );

    public boolean isValid(TriageModelOutput output) {
        if (output == null) {
            return false;
        }
        return CATEGORIES.contains(norm(output.category()))
                && PRIORITIES.contains(norm(output.priority()))
                && SENTIMENTS.contains(norm(output.sentiment()))
                && TEAMS.contains(norm(output.suggestedTeam()))
                && output.draftedReply() != null
                && !output.draftedReply().isBlank();
    }

    public TriageModelOutput normalize(TriageModelOutput output) {
        return new TriageModelOutput(
                norm(output.category()),
                norm(output.priority()),
                norm(output.sentiment()),
                norm(output.suggestedTeam()),
                output.draftedReply().trim()
        );
    }

    public TriageModelOutput fallback(String subject, String body) {
        String text = ((subject == null ? "" : subject) + " " + (body == null ? "" : body)).toLowerCase(Locale.ROOT);
        String category = "OTHER";
        String team = "GENERAL_SUPPORT";
        String priority = "MEDIUM";
        if (containsAny(text, "refund", "invoice", "charge", "billing", "prorat")) {
            category = "BILLING";
            team = "BILLING_OPS";
        } else if (containsAny(text, "card", "payment", "declined", "payout")) {
            category = "PAYMENT";
            team = "PAYMENTS";
        } else if (containsAny(text, "vat", "tax", "gst")) {
            category = "TAX";
            team = "TAX";
        } else if (containsAny(text, "cancel", "upgrade", "downgrade", "plan", "subscription")) {
            category = "SUBSCRIPTION";
            team = "CUSTOMER_SUCCESS";
        } else if (containsAny(text, "api", "webhook", "500", "outage", "bug")) {
            category = "TECHNICAL";
            team = "ENGINEERING";
        }
        if (containsAny(text, "urgent", "asap", "immediately", "legal", "chargeback")) {
            priority = "URGENT";
        } else if (containsAny(text, "angry", "unacceptable", "lawyer")) {
            priority = "HIGH";
        }
        String sentiment = containsAny(text, "angry", "furious", "unacceptable") ? "ANGRY"
                : containsAny(text, "disappointed", "frustrated", "not happy") ? "NEGATIVE"
                : "NEUTRAL";
        String reply = "Thanks for contacting Ledgerly Support. We received your ticket about \""
                + (subject == null ? "your request" : subject)
                + "\" and a specialist from " + team + " will follow up. "
                + "If this is about a payment or invoice, please include the invoice number in your reply.";
        return new TriageModelOutput(category, priority, sentiment, team, reply);
    }

    private boolean containsAny(String text, String... needles) {
        for (String needle : needles) {
            if (text.contains(needle)) {
                return true;
            }
        }
        return false;
    }

    private String norm(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT).replace(' ', '_');
    }
}
