package com.morality.backend.media;

import com.morality.backend.experience.Experience;
import com.morality.backend.experience.ExperienceService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class MediaService {
    private final MediaAssetRepository media;
    private final ExperienceService experiences;
    private final MediaStorage storage;

    public MediaService(MediaAssetRepository media, ExperienceService experiences, MediaStorage storage) {
        this.media = media;
        this.experiences = experiences;
        this.storage = storage;
    }

    public List<MediaAssetResponse> list(UUID experienceId) {
        experiences.requireOwnedExperience(experienceId);
        return media.findAllByExperience_IdOrderByCreatedAtAscIdAsc(experienceId).stream().map(MediaAssetResponse::from).toList();
    }

    public MediaAssetResponse get(UUID experienceId, UUID id) {
        experiences.requireOwnedExperience(experienceId);
        return MediaAssetResponse.from(find(experienceId, id));
    }

    public Download content(UUID experienceId, UUID id) {
        experiences.requireOwnedExperience(experienceId);
        return download(find(experienceId, id));
    }

    public Download publishedContent(UUID experienceId, UUID mediaId) {
        MediaAsset asset = media.findPublished(experienceId, mediaId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Published media not found"));
        return download(asset);
    }

    public Download versionContent(UUID versionId, UUID mediaId) {
        return download(media.findInVersion(versionId, mediaId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Session media not found")));
    }

    private Download download(MediaAsset asset) {
        return new Download(storage.read(asset.getStorageKey()), asset.getContentType(), asset.getOriginalFilename());
    }

    @Transactional
    public MediaAssetResponse upload(UUID experienceId, MultipartFile upload) {
        Experience experience = experiences.requireOwnedExperienceForUpdate(experienceId);
        MediaStorage.StoredFile stored = storage.store(upload);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCompletion(int status) {
                    if (status != STATUS_COMMITTED) storage.remove(stored.key());
                }
            });
        }
        try {
            return MediaAssetResponse.from(media.saveAndFlush(new MediaAsset(experience, stored.originalFilename(),
                    stored.key(), stored.contentType(), stored.size())));
        } catch (RuntimeException exception) {
            storage.remove(stored.key());
            throw exception;
        }
    }

    @Transactional
    public void delete(UUID experienceId, UUID id) {
        experiences.requireOwnedExperienceForUpdate(experienceId);
        MediaAsset asset = find(experienceId, id);
        // Flush BEFORE touching persistent bytes: FK references from blocks and published versions make this a 409.
        media.delete(asset);
        media.flush();
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCommit() { storage.remove(asset.getStorageKey()); }
            });
        } else {
            storage.remove(asset.getStorageKey());
        }
    }

    private MediaAsset find(UUID experienceId, UUID id) {
        return media.findByIdAndExperience_Id(id, experienceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Media not found in this experience"));
    }

    public record Download(byte[] bytes, String contentType, String filename) { }
}
