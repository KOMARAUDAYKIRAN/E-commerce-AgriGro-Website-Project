package com.agriBazaar.backend.services;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.*;
import java.util.Locale;
import java.util.UUID;

@Service
public class ImageUploadService {
    private final Path root;
    public ImageUploadService(@Value("${app.upload-dir}") String directory) {
        root = Path.of(directory).toAbsolutePath().normalize();
    }

    public String store(MultipartFile file) {
        if (file == null || file.isEmpty() || file.getSize() > 5L*1024*1024) throw invalid();
        try (var input = file.getInputStream(); ImageInputStream imageInput = ImageIO.createImageInputStream(input)) {
            if (imageInput == null) throw invalid();
            var readers = ImageIO.getImageReaders(imageInput);
            if (!readers.hasNext()) throw invalid();
            ImageReader reader = readers.next();
            BufferedImage raster;
            String format;
            try {
                reader.setInput(imageInput,true,true);
                format = reader.getFormatName().toLowerCase(Locale.ROOT);
                if (!format.equals("png") && !format.equals("jpeg") && !format.equals("jpg")) throw invalid();
                int width = reader.getWidth(0), height = reader.getHeight(0);
                if (width < 1 || height < 1 || width > 4096 || height > 4096 || (long)width*height > 12_000_000L) throw invalid();
                raster = reader.read(0);
                if (raster == null) throw invalid();
            } finally {
                reader.dispose();
            }
            Files.createDirectories(root);
            // Re-encode decoded pixels as PNG: never trust the submitted name, MIME or appended bytes.
            String filename = UUID.randomUUID()+".png";
            Path target = root.resolve(filename);
            try (var output = Files.newOutputStream(target,StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE)) {
                if (!ImageIO.write(raster,"png",output)) throw new IOException("PNG encoder unavailable");
            } catch (IOException | RuntimeException ex) {
                Files.deleteIfExists(target);
                throw ex;
            }
            return "/uploads/"+filename;
        } catch (ResponseStatusException ex) {
            throw ex;
        } catch (IOException | RuntimeException ex) {
            throw invalid();
        }
    }

    public void discard(String url) {
        if (url == null || !url.matches("/uploads/[0-9a-f-]{36}\\.png")) return;
        try { Files.deleteIfExists(root.resolve(url.substring("/uploads/".length()))); }
        catch (IOException ignored) { /* orphan file can be removed by maintenance */ }
    }

    private ResponseStatusException invalid() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST,"Upload a valid PNG/JPEG under 5 MB, max 4096 pixels per side");
    }
}
