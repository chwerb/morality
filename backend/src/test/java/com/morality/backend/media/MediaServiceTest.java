package com.morality.backend.media;

import com.morality.backend.experience.Experience;
import com.morality.backend.experience.ExperienceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MediaServiceTest {
    @Mock MediaAssetRepository media;
    @Mock ExperienceService experiences;
    @Mock Experience experience;
    @TempDir Path directory;
    private MediaStorage storage;
    private MediaService service;
    private final UUID experienceId = UUID.randomUUID();

    @BeforeEach
    void setup() {
        storage = new MediaStorage(directory.toString());
        service = new MediaService(media, experiences, storage);
    }

    @Test
    void rejectsOtherWriterBeforeStoringBytesOrQueryingMetadata() throws Exception {
        when(experiences.requireOwnedExperienceForUpdate(experienceId)).thenThrow(new AccessDeniedException("Not owner"));
        assertThatThrownBy(() -> service.upload(experienceId, file())).isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(media);
        try (var files = Files.list(directory)) { assertThat(files.toList()).isEmpty(); }
    }

    @Test
    void failedMetadataSaveRemovesUploadedFile() throws Exception {
        when(experiences.requireOwnedExperienceForUpdate(experienceId)).thenReturn(experience);
        when(media.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("Gone parent"));
        assertThatThrownBy(() -> service.upload(experienceId, file())).isInstanceOf(DataIntegrityViolationException.class);
        try (var files = Files.list(directory)) { assertThat(files.toList()).isEmpty(); }
    }

    @Test
    void outerTransactionRollbackRemovesUploadedFile() throws Exception {
        when(experiences.requireOwnedExperienceForUpdate(experienceId)).thenReturn(experience);
        when(experience.getId()).thenReturn(experienceId);
        when(media.saveAndFlush(any())).thenAnswer(invocation -> {
            MediaAsset result = invocation.getArgument(0);
            ReflectionTestUtils.setField(result, "id", UUID.randomUUID());
            return result;
        });
        TransactionSynchronizationManager.initSynchronization();
        try {
            service.upload(experienceId, file());
            try (var files = Files.list(directory)) { assertThat(files.toList()).hasSize(1); }
            for (var synchronization : TransactionSynchronizationManager.getSynchronizations()) {
                synchronization.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK);
            }
            try (var files = Files.list(directory)) { assertThat(files.toList()).isEmpty(); }
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void referencedMediaDeletionRetainsTheBytes() throws Exception {
        var stored = storage.store(file());
        UUID id = UUID.randomUUID();
        MediaAsset asset = new MediaAsset(experience, stored.originalFilename(), stored.key(), stored.contentType(), stored.size());
        when(media.findByIdAndExperience_Id(id, experienceId)).thenReturn(Optional.of(asset));
        doThrow(new DataIntegrityViolationException("Referenced")).when(media).flush();
        assertThatThrownBy(() -> service.delete(experienceId, id)).isInstanceOf(DataIntegrityViolationException.class);
        assertThat(storage.read(stored.key())).containsExactly(MediaStorageTest.png());
    }

    private MockMultipartFile file() throws Exception {
        return new MockMultipartFile("file", "test.png", "image/png", MediaStorageTest.png());
    }
}
