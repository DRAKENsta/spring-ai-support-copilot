package dev.ledgerly.copilot.document;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DocumentParserTest {

    private final DocumentParser parser = new DocumentParser();

    @Test
    void parsesMarkdown() {
        var parsed = parser.parse("refunds.md", "text/markdown",
                "# Refunds\n14 day window".getBytes(StandardCharsets.UTF_8));
        assertThat(parsed.text()).contains("14 day window");
    }

    @Test
    void stripsHtmlScripts() {
        var parsed = parser.parse("page.html", "text/html",
                "<html><script>alert(1)</script><body><p>Invoice INV-2026-000184</p></body></html>"
                        .getBytes(StandardCharsets.UTF_8));
        assertThat(parsed.text()).contains("INV-2026-000184");
        assertThat(parsed.text()).doesNotContain("alert");
    }

    @Test
    void rejectsUnknownExtension() {
        assertThatThrownBy(() -> parser.parse("notes.exe", "application/octet-stream", new byte[]{1, 2, 3}))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
