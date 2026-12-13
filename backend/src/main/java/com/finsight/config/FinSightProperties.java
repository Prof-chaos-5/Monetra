package com.finsight.config;

import java.math.BigDecimal;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Configuration properties for FinSight AI and analytics thresholds.
 */
@Component
@ConfigurationProperties(prefix = "finsight")
public class FinSightProperties {

    private Ai ai = new Ai();
    private Analytics analytics = new Analytics();
    private Security security = new Security();

    public Ai getAi() {
        return ai;
    }

    public void setAi(Ai ai) {
        this.ai = ai;
    }

    public Analytics getAnalytics() {
        return analytics;
    }

    public void setAnalytics(Analytics analytics) {
        this.analytics = analytics;
    }

    public Security getSecurity() {
        return security;
    }

    public void setSecurity(Security security) {
        this.security = security;
    }

    public static class Ai {
        private Groq groq = new Groq();

        public Groq getGroq() {
            return groq;
        }

        public void setGroq(Groq groq) {
            this.groq = groq;
        }
    }

    public static class Groq {
        private String baseUrl = "https://api.groq.com/openai/v1";
        private String apiKey = "";
        private String model = "llama-3.3-70b-versatile";
        private int timeoutMs = 10000;

        public String getBaseUrl() {
            return baseUrl;
        }

        public void setBaseUrl(String baseUrl) {
            this.baseUrl = baseUrl;
        }

        public String getApiKey() {
            return apiKey;
        }

        public void setApiKey(String apiKey) {
            this.apiKey = apiKey;
        }

        public String getModel() {
            return model;
        }

        public void setModel(String model) {
            this.model = model;
        }

        public int getTimeoutMs() {
            return timeoutMs;
        }

        public void setTimeoutMs(int timeoutMs) {
            this.timeoutMs = timeoutMs;
        }
    }

    public static class Analytics {
        private BigDecimal anomalyMultiplier = new BigDecimal("2.00");

        public BigDecimal getAnomalyMultiplier() {
            return anomalyMultiplier;
        }

        public void setAnomalyMultiplier(BigDecimal anomalyMultiplier) {
            this.anomalyMultiplier = anomalyMultiplier;
        }
    }

    public static class Security {
        private Jwt jwt = new Jwt();

        public Jwt getJwt() {
            return jwt;
        }

        public void setJwt(Jwt jwt) {
            this.jwt = jwt;
        }
    }

    public static class Jwt {
        private String secret = "change_this_to_a_256_bit_secret_key_for_production_dev_only_123456";
        private long expirationMs = 86400000L;

        public String getSecret() {
            return secret;
        }

        public void setSecret(String secret) {
            this.secret = secret;
        }

        public long getExpirationMs() {
            return expirationMs;
        }

        public void setExpirationMs(long expirationMs) {
            this.expirationMs = expirationMs;
        }
    }
}
