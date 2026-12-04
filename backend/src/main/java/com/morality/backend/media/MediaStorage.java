package com.morality.backend.media;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Iterator;
import java.util.UUID;

@Component
public class MediaStorage {
    private static final Logger log = LoggerFactory.getLogger(MediaStorage.class);
    private static final long MAX_BYTES = 10L * 1024 * 1024;
    private static final long MAX_PIXELS = 16_000_000;
    private final Path root;

    public MediaStorage(@Value("${app.media.storage-root:./uploads}") String directory) {
        root = Path.of(directory).toAbsolutePath().normalize();
    }

    StoredFile store(MultipartFile upload) {
        if (upload.isEmpty()) throw failure(HttpStatus.BAD_REQUEST, "An image file is required");
        if (upload.getSize() > MAX_BYTES) throw failure(HttpStatus.PAYLOAD_TOO_LARGE, "Images must not exceed 10 MiB");
        try {
            // Do not trust the client-reported content type, extension, or file size.
            byte[] bytes;
            try (var input = upload.getInputStream()) {
                bytes = input.readNBytes((int) MAX_BYTES + 1);
            }
            if (bytes.length > MAX_BYTES) throw failure(HttpStatus.PAYLOAD_TOO_LARGE, "Images must not exceed 10 MiB");
            String format = inspectImage(bytes);
            String extension = format.equals("jpeg") ? "jpg" : format;
            String key = UUID.randomUUID() + "." + extension;
            Files.createDirectories(root);
            boolean created = false;
            try (var output = Files.newOutputStream(resolve(key), StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {
                created = true;
                output.write(bytes);
            } catch (IOException exception) {
                if (created) remove(key);
                throw exception;
            }
            return new StoredFile(key, safeFilename(upload.getOriginalFilename()), "image/" + format, bytes.length);
        } catch (IOException exception) {
            throw failure(HttpStatus.INTERNAL_SERVER_ERROR, "Unable to store the uploaded media");
        }
    }

    byte[] read(String key) {
        Path file = resolve(key);
        if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
            throw failure(HttpStatus.NOT_FOUND, "Media content is unavailable");
        }
        try {
            try (var input = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) {
                byte[] bytes = input.readNBytes((int) MAX_BYTES + 1);
                if (bytes.length > MAX_BYTES) throw failure(HttpStatus.INTERNAL_SERVER_ERROR, "Media content exceeds the storage limit");
                return bytes;
            }
        } catch (IOException exception) {
            throw failure(HttpStatus.INTERNAL_SERVER_ERROR, "Unable to read media content");
        }
    }

    void remove(String key) {
        try {
            Files.deleteIfExists(resolve(key));
        } catch (IOException exception) {
            // A failed cleanup leaves an orphan, never a dangling reference to a deleted file.
            log.warn("Media cleanup could not remove a stored object; manual cleanup may be needed");
        }
    }

    private Path resolve(String key) {
        if (key == null || !key.matches("[a-f0-9-]{36}\\.(png|jpg|gif)")) {
            throw failure(HttpStatus.NOT_FOUND, "Media content is unavailable");
        }
        Path file = root.resolve(key).normalize();
        if (!file.getParent().equals(root)) throw failure(HttpStatus.NOT_FOUND, "Media content is unavailable");
        return file;
    }

    private String inspectImage(byte[] bytes) {
        String expected;
        if (bytes.length >= 8 && bytes[0] == (byte) 0x89 && bytes[1] == 'P' && bytes[2] == 'N' && bytes[3] == 'G'
                && bytes[4] == 13 && bytes[5] == 10 && bytes[6] == 26 && bytes[7] == 10) expected = "png";
        else if (bytes.length >= 3 && bytes[0] == (byte) 0xff && bytes[1] == (byte) 0xd8 && bytes[2] == (byte) 0xff) expected = "jpeg";
        else if (bytes.length >= 6 && new String(bytes, 0, 6, java.nio.charset.StandardCharsets.US_ASCII).matches("GIF8[79]a")) expected = "gif";
        else throw failure(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Only valid PNG, JPEG and GIF images are supported");

        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw failure(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "The image cannot be decoded");
            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width <= 0 || height <= 0 || width > 8192 || height > 8192 || (long) width * height > MAX_PIXELS) {
                    throw failure(HttpStatus.BAD_REQUEST, "Image dimensions exceed 8192 per side or 16 million pixels");
                }
                if (!reader.getFormatName().equalsIgnoreCase(expected) || reader.read(0) == null) {
                    throw failure(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "The image cannot be decoded");
                }
            } finally {
                reader.dispose();
            }
            return expected;
        } catch (IOException | IllegalArgumentException exception) {
            throw failure(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "The image cannot be decoded");
        }
    }

    private String safeFilename(String supplied) {
        if (supplied == null) return "image";
        String cleaned = supplied.replace('\\', '/');
        cleaned = cleaned.substring(cleaned.lastIndexOf('/') + 1).replaceAll("\\p{Cntrl}", "").strip();
        if (cleaned.isEmpty()) return "image";
        return cleaned.substring(0, Math.min(cleaned.length(), 160));
    }

    private ResponseStatusException failure(HttpStatus status, String message) {
        return new ResponseStatusException(status, message);
    }

    record StoredFile(String key, String originalFilename, String contentType, long size) { }
}
