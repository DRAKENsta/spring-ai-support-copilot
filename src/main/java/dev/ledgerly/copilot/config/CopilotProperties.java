package dev.ledgerly.copilot.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "copilot")
public class CopilotProperties {

    private final Rag rag = new Rag();
    private final Cache cache = new Cache();
    private final RateLimit rateLimit = new RateLimit();
    private final Limits limits = new Limits();
    private final Model model = new Model();
    private final KafkaTopics kafka = new KafkaTopics();
    private final Eval eval = new Eval();
    private final Security security = new Security();

    public Rag getRag() {
        return rag;
    }

    public Cache getCache() {
        return cache;
    }

    public RateLimit getRateLimit() {
        return rateLimit;
    }

    public Limits getLimits() {
        return limits;
    }

    public Model getModel() {
        return model;
    }

    public KafkaTopics getKafka() {
        return kafka;
    }

    public Eval getEval() {
        return eval;
    }

    public Security getSecurity() {
        return security;
    }

    public static class Rag {
        private int topK = 5;
        private double similarityThreshold = 0.45;
        private int chunkSize = 900;
        private int chunkOverlap = 150;
        private int maxContextChars = 8000;

        public int getTopK() {
            return topK;
        }

        public void setTopK(int topK) {
            this.topK = topK;
        }

        public double getSimilarityThreshold() {
            return similarityThreshold;
        }

        public void setSimilarityThreshold(double similarityThreshold) {
            this.similarityThreshold = similarityThreshold;
        }

        public int getChunkSize() {
            return chunkSize;
        }

        public void setChunkSize(int chunkSize) {
            this.chunkSize = chunkSize;
        }

        public int getChunkOverlap() {
            return chunkOverlap;
        }

        public void setChunkOverlap(int chunkOverlap) {
            this.chunkOverlap = chunkOverlap;
        }

        public int getMaxContextChars() {
            return maxContextChars;
        }

        public void setMaxContextChars(int maxContextChars) {
            this.maxContextChars = maxContextChars;
        }
    }

    public static class Cache {
        private boolean enabled = true;
        private long ttlSeconds = 600;
        private boolean semanticEnabled = false;
        private double semanticThreshold = 0.95;

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public long getTtlSeconds() {
            return ttlSeconds;
        }

        public void setTtlSeconds(long ttlSeconds) {
            this.ttlSeconds = ttlSeconds;
        }

        public boolean isSemanticEnabled() {
            return semanticEnabled;
        }

        public void setSemanticEnabled(boolean semanticEnabled) {
            this.semanticEnabled = semanticEnabled;
        }

        public double getSemanticThreshold() {
            return semanticThreshold;
        }

        public void setSemanticThreshold(double semanticThreshold) {
            this.semanticThreshold = semanticThreshold;
        }
    }

    public static class RateLimit {
        private boolean enabled = true;
        private long capacity = 60;
        private long refillTokens = 60;
        private long refillPeriodSeconds = 60;

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public long getCapacity() {
            return capacity;
        }

        public void setCapacity(long capacity) {
            this.capacity = capacity;
        }

        public long getRefillTokens() {
            return refillTokens;
        }

        public void setRefillTokens(long refillTokens) {
            this.refillTokens = refillTokens;
        }

        public long getRefillPeriodSeconds() {
            return refillPeriodSeconds;
        }

        public void setRefillPeriodSeconds(long refillPeriodSeconds) {
            this.refillPeriodSeconds = refillPeriodSeconds;
        }
    }

    public static class Limits {
        private int maxQuestionChars = 2000;
        private int maxTicketChars = 8000;
        private int maxUploadBytes = 5 * 1024 * 1024;
        private int maxDocumentsPerTenant = 500;

        public int getMaxQuestionChars() {
            return maxQuestionChars;
        }

        public void setMaxQuestionChars(int maxQuestionChars) {
            this.maxQuestionChars = maxQuestionChars;
        }

        public int getMaxTicketChars() {
            return maxTicketChars;
        }

        public void setMaxTicketChars(int maxTicketChars) {
            this.maxTicketChars = maxTicketChars;
        }

        public int getMaxUploadBytes() {
            return maxUploadBytes;
        }

        public void setMaxUploadBytes(int maxUploadBytes) {
            this.maxUploadBytes = maxUploadBytes;
        }

        public int getMaxDocumentsPerTenant() {
            return maxDocumentsPerTenant;
        }

        public void setMaxDocumentsPerTenant(int maxDocumentsPerTenant) {
            this.maxDocumentsPerTenant = maxDocumentsPerTenant;
        }
    }

    public static class Model {
        private String chatModel = "llama3.2:3b";
        private String embeddingModel = "nomic-embed-text";
        private int embeddingDimensions = 768;
        private double inputTokenPricePer1k = 0.0;
        private double outputTokenPricePer1k = 0.0;
        private long timeoutMs = 120_000;

        public String getChatModel() {
            return chatModel;
        }

        public void setChatModel(String chatModel) {
            this.chatModel = chatModel;
        }

        public String getEmbeddingModel() {
            return embeddingModel;
        }

        public void setEmbeddingModel(String embeddingModel) {
            this.embeddingModel = embeddingModel;
        }

        public int getEmbeddingDimensions() {
            return embeddingDimensions;
        }

        public void setEmbeddingDimensions(int embeddingDimensions) {
            this.embeddingDimensions = embeddingDimensions;
        }

        public double getInputTokenPricePer1k() {
            return inputTokenPricePer1k;
        }

        public void setInputTokenPricePer1k(double inputTokenPricePer1k) {
            this.inputTokenPricePer1k = inputTokenPricePer1k;
        }

        public double getOutputTokenPricePer1k() {
            return outputTokenPricePer1k;
        }

        public void setOutputTokenPricePer1k(double outputTokenPricePer1k) {
            this.outputTokenPricePer1k = outputTokenPricePer1k;
        }

        public long getTimeoutMs() {
            return timeoutMs;
        }

        public void setTimeoutMs(long timeoutMs) {
            this.timeoutMs = timeoutMs;
        }
    }

    public static class KafkaTopics {
        private String ingestionTopic = "kb.ingestion.jobs";
        private String ingestionDlt = "kb.ingestion.jobs.DLT";
        private String consumerGroup = "kb-ingestion";

        public String getIngestionTopic() {
            return ingestionTopic;
        }

        public void setIngestionTopic(String ingestionTopic) {
            this.ingestionTopic = ingestionTopic;
        }

        public String getIngestionDlt() {
            return ingestionDlt;
        }

        public void setIngestionDlt(String ingestionDlt) {
            this.ingestionDlt = ingestionDlt;
        }

        public String getConsumerGroup() {
            return consumerGroup;
        }

        public void setConsumerGroup(String consumerGroup) {
            this.consumerGroup = consumerGroup;
        }
    }

    public static class Eval {
        private boolean enabled = false;
        private String dataset = "classpath:eval/golden-qa.json";
        private String output = "eval/results/latest.json";

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getDataset() {
            return dataset;
        }

        public void setDataset(String dataset) {
            this.dataset = dataset;
        }

        public String getOutput() {
            return output;
        }

        public void setOutput(String output) {
            this.output = output;
        }
    }

    public static class Security {
        private String issuerUri = "http://localhost:8180/realms/ledgerly";

        public String getIssuerUri() {
            return issuerUri;
        }

        public void setIssuerUri(String issuerUri) {
            this.issuerUri = issuerUri;
        }
    }
}
