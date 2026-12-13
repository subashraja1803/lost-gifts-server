package com.lostgifts.server.repository;

import com.google.cloud.firestore.CollectionReference;
import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.Query;
import com.google.cloud.firestore.QuerySnapshot;
import com.lostgifts.server.config.AppProperties;
import com.lostgifts.server.model.User;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ExecutionException;

/**
 * Firestore-backed {@link UserRepository} operating on {@code registeredUsers}.
 */
public class FirestoreUserRepository implements UserRepository {

    private final Firestore firestore;
    private final String collectionName;

    public FirestoreUserRepository(Firestore firestore, AppProperties properties) {
        this.firestore = firestore;
        this.collectionName = properties.getFirebase().getUsersCollection();
    }

    @Override
    public Optional<User> findByUsername(String username) {
        return findFirstByField("username", username);
    }

    @Override
    public Optional<User> findByEmail(String email) {
        return findFirstByField("email", email);
    }

    @Override
    public Optional<Long> findMaxUserId() {
        try {
            QuerySnapshot snapshot = usersCollection()
                    .orderBy("userId", Query.Direction.DESCENDING)
                    .limit(1)
                    .get()
                    .get();
            if (snapshot.isEmpty()) {
                return Optional.empty();
            }
            User topUser = mapDocument(snapshot.getDocuments().get(0));
            return Optional.ofNullable(topUser != null ? topUser.getUserId() : null);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while querying max userId from Firestore", ex);
        } catch (ExecutionException ex) {
            throw new IllegalStateException("Error querying max userId from Firestore", ex.getCause());
        }
    }

    @Override
    public void save(User user) {
        try {
            Map<String, Object> docData = new HashMap<>();
            docData.put("userId", user.getUserId());
            docData.put("username", user.getUsername());
            docData.put("email", user.getEmail());
            docData.put("password", user.getPassword());
            docData.put("fullName", user.getFullName());
            docData.put("profilePicture", user.getProfilePicture() != null ? user.getProfilePicture() : "");
            docData.put("createdAt", user.getCreatedAt());

            usersCollection().document().set(docData).get();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while saving user to Firestore", ex);
        } catch (ExecutionException ex) {
            throw new IllegalStateException("Error saving user to Firestore", ex.getCause());
        }
    }

    @Override
    public void updateUsername(String oldUsername, User user) {
        updateSingleField(user.getId(), "username", user.getUsername());
    }

    @Override
    public void updatePassword(User user) {
        updateSingleField(user.getId(), "password", user.getPassword());
    }

    @Override
    public void updateProfilePicture(User user) {
        updateSingleField(
                user.getId(),
                "profilePicture",
                user.getProfilePicture() != null ? user.getProfilePicture() : ""
        );
    }

    private void updateSingleField(String docId, String field, String value) {
        try {
            usersCollection().document(docId).update(field, value).get();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while updating " + field + " in Firestore", ex);
        } catch (ExecutionException ex) {
            throw new IllegalStateException("Error updating " + field + " in Firestore", ex.getCause());
        }
    }

    private Optional<User> findFirstByField(String field, String value) {
        try {
            QuerySnapshot snapshot = usersCollection()
                    .whereEqualTo(field, value)
                    .limit(1)
                    .get()
                    .get();
            if (snapshot.isEmpty()) {
                return Optional.empty();
            }
            return Optional.ofNullable(mapDocument(snapshot.getDocuments().get(0)));
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while querying Firestore by " + field, ex);
        } catch (ExecutionException ex) {
            throw new IllegalStateException("Error querying Firestore by " + field, ex.getCause());
        }
    }

    private CollectionReference usersCollection() {
        return firestore.collection(collectionName);
    }

    private User mapDocument(DocumentSnapshot doc) {
        User user = doc.toObject(User.class);
        if (user != null) {
            user.setId(doc.getId());
        }
        return user;
    }
}
