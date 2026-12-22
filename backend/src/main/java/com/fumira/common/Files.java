package com.fumira.common;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.web.multipart.MultipartFile;

/** Le type d'un fichier est déterminé par son contenu, jamais par ce que déclare le navigateur. */
public final class Files {
    public record Upload(String type, byte[] data) {}

    private Files() {}

    public static Upload read(MultipartFile file, boolean allowPdf) {
        if (file == null || file.isEmpty()) throw ApiException.bad("Choisissez un fichier.");
        byte[] d;
        try {
            d = file.getBytes();
        } catch (IOException e) {
            throw ApiException.bad("Le fichier n'a pas pu être lu.");
        }
        String type = detect(d);
        if (type == null || (type.equals("application/pdf") && !allowPdf)) {
            throw ApiException.bad(allowPdf ? "Formats acceptés : PDF, JPG, PNG ou WebP." : "Formats acceptés : JPG, PNG ou WebP.");
        }
        return new Upload(type, d);
    }

    private static String detect(byte[] d) {
        if (d.length < 12) return null;
        if ((d[0] & 0xff) == 0xff && (d[1] & 0xff) == 0xd8 && (d[2] & 0xff) == 0xff) return "image/jpeg";
        if ((d[0] & 0xff) == 0x89 && d[1] == 'P' && d[2] == 'N' && d[3] == 'G') return "image/png";
        String head = new String(d, 0, 12, StandardCharsets.ISO_8859_1);
        if (head.startsWith("RIFF") && head.endsWith("WEBP")) return "image/webp";
        if (head.startsWith("%PDF-")) return "application/pdf";
        return null;
    }
}
