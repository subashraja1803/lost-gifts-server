package com.lostgifts.server.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Application-level configuration properties mapped from environment / application.yml.
 */
@ConfigurationProperties(prefix = "app")
public class AppProperties {

    private String cryptoKey;
    private String jwtSecret;
    private long jwtExpirationMs = 8 * 60 * 60 * 1000L;
    private long sessionInactivityMs = 8 * 60 * 60 * 1000L;
    private long otpExpirationMinutes = 10L;
    private Firebase firebase = new Firebase();
    private Mail mail = new Mail();

    public String getCryptoKey() {
        return cryptoKey;
    }

    public void setCryptoKey(String cryptoKey) {
        this.cryptoKey = cryptoKey;
    }

    public String getJwtSecret() {
        return jwtSecret;
    }

    public void setJwtSecret(String jwtSecret) {
        this.jwtSecret = jwtSecret;
    }

    public long getJwtExpirationMs() {
        return jwtExpirationMs;
    }

    public void setJwtExpirationMs(long jwtExpirationMs) {
        this.jwtExpirationMs = jwtExpirationMs;
    }

    public long getSessionInactivityMs() {
        return sessionInactivityMs;
    }

    public void setSessionInactivityMs(long sessionInactivityMs) {
        this.sessionInactivityMs = sessionInactivityMs;
    }

    public long getOtpExpirationMinutes() {
        return otpExpirationMinutes;
    }

    public void setOtpExpirationMinutes(long otpExpirationMinutes) {
        this.otpExpirationMinutes = otpExpirationMinutes;
    }

    public Firebase getFirebase() {
        return firebase;
    }

    public void setFirebase(Firebase firebase) {
        this.firebase = firebase;
    }

    public Mail getMail() {
        return mail;
    }

    public void setMail(Mail mail) {
        this.mail = mail;
    }

    public static class Firebase {
        private boolean enabled = true;
        private String projectId = "lost-gifts-2024";
        private String apiKey = "";
        private String credentialsPath = "";
        private String credentialsJson = "";
        private String usersCollection = "registeredUsers";
        private String itemsCollection = "lostGiftsItems";
        private String requestsCollection = "itemRequests";
        private String messagesCollection = "itemMessages";
        private String reportsCollection = "itemReports";
        private String restBaseUrl = "https://firestore.googleapis.com/v1";

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getProjectId() {
            return projectId;
        }

        public void setProjectId(String projectId) {
            this.projectId = projectId;
        }

        public String getApiKey() {
            return apiKey;
        }

        public void setApiKey(String apiKey) {
            this.apiKey = apiKey;
        }

        public String getCredentialsPath() {
            return credentialsPath;
        }

        public void setCredentialsPath(String credentialsPath) {
            this.credentialsPath = credentialsPath;
        }

        public String getCredentialsJson() {
            return credentialsJson;
        }

        public void setCredentialsJson(String credentialsJson) {
            this.credentialsJson = credentialsJson;
        }

        public String getUsersCollection() {
            return usersCollection;
        }

        public void setUsersCollection(String usersCollection) {
            this.usersCollection = usersCollection;
        }

        public String getItemsCollection() {
            return itemsCollection;
        }

        public void setItemsCollection(String itemsCollection) {
            this.itemsCollection = itemsCollection;
        }

        public String getRequestsCollection() {
            return requestsCollection;
        }

        public void setRequestsCollection(String requestsCollection) {
            this.requestsCollection = requestsCollection;
        }

        public String getMessagesCollection() {
            return messagesCollection;
        }

        public void setMessagesCollection(String messagesCollection) {
            this.messagesCollection = messagesCollection;
        }

        public String getReportsCollection() {
            return reportsCollection;
        }

        public void setReportsCollection(String reportsCollection) {
            this.reportsCollection = reportsCollection;
        }

        public String getRestBaseUrl() {
            return restBaseUrl;
        }

        public void setRestBaseUrl(String restBaseUrl) {
            this.restBaseUrl = restBaseUrl;
        }
    }

    public static class Mail {
        private String from = "";
        private String otpSubject = "Lost Gifts OTP Verification";

        public String getFrom() {
            return from;
        }

        public void setFrom(String from) {
            this.from = from;
        }

        public String getOtpSubject() {
            return otpSubject;
        }

        public void setOtpSubject(String otpSubject) {
            this.otpSubject = otpSubject;
        }
    }
}
