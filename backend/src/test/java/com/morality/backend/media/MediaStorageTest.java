package com.morality.backend.media;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MediaStorageTest {
    @TempDir Path directory;

    @Test
    void ignoresClientMimeAndFilenameAndPersistsAcrossStorageInstances() throws Exception {
        MediaStorage storage = new MediaStorage(directory.toString());
        byte[] bytes = png();
        var stored = storage.store(new MockMultipartFile("file", "../../somewhere\\portrait.png", "text/html", bytes));
        assertThat(stored.contentType()).isEqualTo("image/png");
        assertThat(stored.originalFilename()).isEqualTo("portrait.png");
        assertThat(stored.key()).matches("[a-f0-9-]{36}\\.png");
        assertThat(new MediaStorage(directory.toString()).read(stored.key())).containsExactly(bytes);
        storage.remove(stored.key());
        try (var files = Files.list(directory)) { assertThat(files.toList()).isEmpty(); }
    }

    @Test
    void rejectsSvgEvenWhenDisguisedAsPngAndRejectsSignatureOnlyTruncation() {
        MediaStorage storage = new MediaStorage(directory.toString());
        for (byte[] input : new byte[][] {"<svg onload='alert(1)'/>".getBytes(), {(byte)137,80,78,71,13,10,26,10}}) {
            assertThatThrownBy(() -> storage.store(new MockMultipartFile("file", "safe.png", "image/png", input)))
                    .isInstanceOfSatisfying(ResponseStatusException.class,
                            exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE));
        }
    }

    @Test
    void rejectsEmptyOversizedAndTraversalReads() {
        MediaStorage storage = new MediaStorage(directory.toString());
        assertThatThrownBy(() -> storage.store(new MockMultipartFile("file", new byte[0])))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        assertThatThrownBy(() -> storage.store(new MockMultipartFile("file", new byte[10 * 1024 * 1024 + 1])))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.PAYLOAD_TOO_LARGE));
        assertThatThrownBy(() -> storage.read("../secret.png"))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void rejectsExcessiveDimensionsBeforePixelDecode() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(8193, 1, BufferedImage.TYPE_INT_RGB), "png", bytes);
        assertThatThrownBy(() -> new MediaStorage(directory.toString()).store(
                new MockMultipartFile("file", "wide.png", "image/png", bytes.toByteArray())))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    static byte[] png() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "png", bytes);
        return bytes.toByteArray();
    }
}
