package com.corplearning.common;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.persistence.*;
import java.time.Instant;
import java.util.Optional;

@Entity
@Table(name = "app_metadata")
class AppMetadata {
    @Id
    @Column(name = "meta_key")
    private String key;
    @Column(name = "meta_value")
    private String value;
    @Column(name = "updated_at")
    private Instant updatedAt;

    public String getKey() { return key; }
    public void setKey(String key) { this.key = key; }
    public String getValue() { return value; }
    public void setValue(String value) { this.value = value; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}

@org.springframework.stereotype.Repository
interface AppMetadataRepository extends org.springframework.data.jpa.repository.JpaRepository<AppMetadata, String> {}

@Service
class AppMetadataService {
    static final String LAST_INGEST_AT = "last_ingest_at";

    private final AppMetadataRepository repository;

    AppMetadataService(AppMetadataRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public void set(String key, String value) {
        AppMetadata m = repository.findById(key).orElseGet(AppMetadata::new);
        m.setKey(key);
        m.setValue(value);
        m.setUpdatedAt(Instant.now());
        repository.save(m);
    }

    public Optional<String> get(String key) {
        return repository.findById(key).map(AppMetadata::getValue);
    }

    public void touchLastIngest() {
        set(LAST_INGEST_AT, Instant.now().toString());
    }

    public Optional<Instant> lastIngestAt() {
        return get(LAST_INGEST_AT).map(Instant::parse);
    }
}
