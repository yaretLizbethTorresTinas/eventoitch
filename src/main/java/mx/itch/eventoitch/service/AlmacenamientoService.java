package mx.itch.eventoitch.service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import mx.itch.eventoitch.exception.ReglaNegocioException;

/** Guarda las imágenes subidas (fotografía de espacios) en la carpeta configurada. */
@Service
public class AlmacenamientoService {

    @Value("${eventoitch.upload-dir:uploads}")
    private String uploadDir;

    /** @return URL relativa (/uploads/...) o null si no se envió archivo. */
    public String guardarImagen(MultipartFile archivo, String subcarpeta) {
        if (archivo == null || archivo.isEmpty()) {
            return null;
        }
        String tipo = archivo.getContentType();
        String extension;
        if ("image/png".equals(tipo)) {
            extension = ".png";
        } else if ("image/jpeg".equals(tipo)) {
            extension = ".jpg";
        } else if ("image/webp".equals(tipo)) {
            extension = ".webp";
        } else {
            throw new ReglaNegocioException("foto", "Solo se permiten imágenes JPG, PNG o WEBP");
        }
        try {
            Path destino = Paths.get(uploadDir, subcarpeta).toAbsolutePath().normalize();
            Files.createDirectories(destino);
            String nombre = UUID.randomUUID() + extension;
            try (InputStream in = archivo.getInputStream()) {
                Files.copy(in, destino.resolve(nombre));
            }
            return "/uploads/" + subcarpeta + "/" + nombre;
        } catch (IOException e) {
            throw new ReglaNegocioException("foto", "No se pudo guardar la imagen. Intenta de nuevo");
        }
    }
}
