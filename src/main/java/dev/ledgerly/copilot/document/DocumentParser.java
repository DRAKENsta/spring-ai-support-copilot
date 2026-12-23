package dev.ledgerly.copilot.document;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;

@Component
public class DocumentParser {

    private static final Set<String> ALLOWED = Set.of(
            "pdf", "md", "markdown", "html", "htm", "txt"
    );

    public ParsedDocument parse(String filename, String contentType, byte[] bytes) {
        String ext = extension(filename);
        if (!ALLOWED.contains(ext)) {
            throw new IllegalArgumentException("Unsupported file type: " + filename
                    + ". Allowed: PDF, Markdown, HTML, TXT.");
        }
        try {
            String text = switch (ext) {
                case "pdf" -> parsePdf(bytes);
                case "html", "htm" -> parseHtml(bytes);
                default -> new String(bytes, StandardCharsets.UTF_8);
            };
            String cleaned = text.replace('\u0000', ' ').trim();
            if (cleaned.isBlank()) {
                throw new IllegalArgumentException("Document contains no extractable text: " + filename);
            }
            return new ParsedDocument(cleaned, ext, contentType == null ? guessContentType(ext) : contentType);
        } catch (IOException e) {
            throw new IllegalArgumentException("Failed to parse " + filename + ": " + e.getMessage(), e);
        }
    }

    public boolean isAllowed(String filename) {
        return ALLOWED.contains(extension(filename));
    }

    private String parsePdf(byte[] bytes) throws IOException {
        try (PDDocument document = Loader.loadPDF(bytes)) {
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            return stripper.getText(document);
        }
    }

    private String parseHtml(byte[] bytes) {
        Document doc = Jsoup.parse(new String(bytes, StandardCharsets.UTF_8));
        doc.select("script,style,noscript").remove();
        return doc.text();
    }

    private String extension(String filename) {
        if (filename == null || !filename.contains(".")) {
            return "";
        }
        return filename.substring(filename.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
    }

    private String guessContentType(String ext) {
        return switch (ext) {
            case "pdf" -> "application/pdf";
            case "html", "htm" -> "text/html";
            case "md", "markdown" -> "text/markdown";
            default -> "text/plain";
        };
    }

    public record ParsedDocument(String text, String extension, String contentType) {
    }
}
