package com.lostgifts.server.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.auth.oauth2.GoogleCredentials;
import com.google.cloud.firestore.Firestore;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.cloud.FirestoreClient;
import com.lostgifts.server.repository.FirestoreItemRepository;
import com.lostgifts.server.repository.FirestoreMessageRepository;
import com.lostgifts.server.repository.FirestoreReportRepository;
import com.lostgifts.server.repository.FirestoreUserRepository;
import com.lostgifts.server.repository.InMemoryItemRepository;
import com.lostgifts.server.repository.InMemoryMessageRepository;
import com.lostgifts.server.repository.InMemoryReportRepository;
import com.lostgifts.server.repository.InMemoryUserRepository;
import com.lostgifts.server.repository.ItemRepository;
import com.lostgifts.server.repository.MessageRepository;
import com.lostgifts.server.repository.ReportRepository;
import com.lostgifts.server.repository.RestFirestoreItemRepository;
import com.lostgifts.server.repository.RestFirestoreMessageRepository;
import com.lostgifts.server.repository.RestFirestoreReportRepository;
import com.lostgifts.server.repository.RestFirestoreUserRepository;
import com.lostgifts.server.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * Configures {@link UserRepository} and {@link ItemRepository} backends:
 * <ul>
 *   <li>In-memory fallback when {@code app.firebase.enabled=false}</li>
 *   <li>Firebase Admin SDK when service account credentials are provided (or ADC fallback)</li>
 *   <li>Firestore REST API when {@code app.firebase.api-key} is provided without service account credentials</li>
 * </ul>
 */
@Configuration
public class FirebaseConfig {

    private static final Logger log = LoggerFactory.getLogger(FirebaseConfig.class);

    @Bean
    public UserRepository userRepository(
            AppProperties properties,
            ResourceLoader resourceLoader,
            RestClient.Builder restClientBuilder,
            ObjectMapper objectMapper
    ) throws IOException {
        AppProperties.Firebase fb = properties.getFirebase();
        if (!fb.isEnabled()) {
            return new InMemoryUserRepository();
        }

        if (useRestApi(fb)) {
            log.info("Database Connected via Firestore REST API (project: {})", fb.getProjectId());
            return new RestFirestoreUserRepository(restClientBuilder, objectMapper, properties);
        }

        FirebaseApp app = getOrInitializeFirebaseApp(fb, resourceLoader);
        Firestore firestore = FirestoreClient.getFirestore(app);
        log.info("Database Connected via Firebase Admin SDK (project: {})", fb.getProjectId());
        return new FirestoreUserRepository(firestore, properties);
    }

    @Bean
    public ItemRepository itemRepository(
            AppProperties properties,
            ResourceLoader resourceLoader,
            RestClient.Builder restClientBuilder,
            ObjectMapper objectMapper
    ) throws IOException {
        AppProperties.Firebase fb = properties.getFirebase();
        if (!fb.isEnabled()) {
            return new InMemoryItemRepository();
        }

        if (useRestApi(fb)) {
            return new RestFirestoreItemRepository(restClientBuilder, objectMapper, properties);
        }

        FirebaseApp app = getOrInitializeFirebaseApp(fb, resourceLoader);
        Firestore firestore = FirestoreClient.getFirestore(app);
        return new FirestoreItemRepository(firestore, properties);
    }

    @Bean
    public MessageRepository messageRepository(
            AppProperties properties,
            ResourceLoader resourceLoader,
            RestClient.Builder restClientBuilder,
            ObjectMapper objectMapper
    ) throws IOException {
        AppProperties.Firebase fb = properties.getFirebase();
        if (!fb.isEnabled()) {
            return new InMemoryMessageRepository();
        }

        if (useRestApi(fb)) {
            return new RestFirestoreMessageRepository(restClientBuilder, objectMapper, properties);
        }

        FirebaseApp app = getOrInitializeFirebaseApp(fb, resourceLoader);
        Firestore firestore = FirestoreClient.getFirestore(app);
        return new FirestoreMessageRepository(firestore, properties);
    }

    @Bean
    public ReportRepository reportRepository(
            AppProperties properties,
            ResourceLoader resourceLoader,
            RestClient.Builder restClientBuilder,
            ObjectMapper objectMapper
    ) throws IOException {
        AppProperties.Firebase fb = properties.getFirebase();
        if (!fb.isEnabled()) {
            return new InMemoryReportRepository();
        }

        if (useRestApi(fb)) {
            return new RestFirestoreReportRepository(restClientBuilder, objectMapper, properties);
        }

        FirebaseApp app = getOrInitializeFirebaseApp(fb, resourceLoader);
        Firestore firestore = FirestoreClient.getFirestore(app);
        return new FirestoreReportRepository(firestore, properties);
    }

    private boolean useRestApi(AppProperties.Firebase fb) {
        boolean hasServiceAccountConfig =
                StringUtils.hasText(fb.getCredentialsJson()) || StringUtils.hasText(fb.getCredentialsPath());
        return !hasServiceAccountConfig && StringUtils.hasText(fb.getApiKey());
    }

    private FirebaseApp getOrInitializeFirebaseApp(AppProperties.Firebase fb, ResourceLoader resourceLoader)
            throws IOException {
        if (!FirebaseApp.getApps().isEmpty()) {
            return FirebaseApp.getInstance();
        }

        GoogleCredentials credentials = resolveCredentials(fb, resourceLoader);
        FirebaseOptions.Builder builder = FirebaseOptions.builder()
                .setCredentials(credentials);

        if (StringUtils.hasText(fb.getProjectId())) {
            builder.setProjectId(fb.getProjectId());
        }

        return FirebaseApp.initializeApp(builder.build());
    }

    private GoogleCredentials resolveCredentials(AppProperties.Firebase fb, ResourceLoader resourceLoader)
            throws IOException {
        if (StringUtils.hasText(fb.getCredentialsJson())) {
            try (InputStream stream = new ByteArrayInputStream(
                    fb.getCredentialsJson().getBytes(StandardCharsets.UTF_8))) {
                return GoogleCredentials.fromStream(stream);
            }
        }

        if (StringUtils.hasText(fb.getCredentialsPath())) {
            String path = fb.getCredentialsPath();
            String location = (path.startsWith("classpath:") || path.startsWith("file:"))
                    ? path
                    : "file:" + path;
            Resource resource = resourceLoader.getResource(location);
            try (InputStream stream = resource.getInputStream()) {
                return GoogleCredentials.fromStream(stream);
            }
        }

        return GoogleCredentials.getApplicationDefault();
    }
}
