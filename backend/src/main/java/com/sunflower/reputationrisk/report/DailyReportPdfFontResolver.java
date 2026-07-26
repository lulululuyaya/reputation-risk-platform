package com.sunflower.reputationrisk.report;

import org.springframework.core.io.ClassPathResource;
import java.io.*;
import java.nio.file.*;
import java.util.List;

final class DailyReportPdfFontResolver {
    record Resolved(Path path, String source) {}
    Resolved resolve(String configured) throws PdfFontException {
        try {
            if (configured != null && !configured.isBlank()) {
                if (configured.startsWith("classpath:")) {
                    ClassPathResource resource = new ClassPathResource(configured.substring("classpath:".length()));
                    if (!resource.exists()) throw new PdfFontException("PDF_FONT_PATH_INVALID");
                    Path temp = Files.createTempFile("daily-report-font-", ".font");
                    try (InputStream in = resource.getInputStream(); OutputStream out = Files.newOutputStream(temp)) { in.transferTo(out); }
                    return new Resolved(temp, "CLASSPATH");
                }
                Path path = Path.of(configured);
                if (!Files.isRegularFile(path) || !Files.isReadable(path)) throw new PdfFontException("PDF_FONT_PATH_INVALID");
                return new Resolved(path, "CONFIGURED");
            }
            for (String candidate : List.of("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttf", "/usr/share/fonts/truetype/noto/NotoSansCJK-Regular.ttf", "/System/Library/AssetsV2/com_apple_MobileAsset_Font8/5d3a1229823fff781c0d9dac611c90f9fc31e138.asset/AssetData/LiHeiPro.ttf")) {
                Path path = Path.of(candidate); if (Files.isRegularFile(path) && Files.isReadable(path)) return new Resolved(path, "SYSTEM_CANDIDATE");
            }
            throw new PdfFontException("PDF_FONT_UNAVAILABLE");
        } catch (PdfFontException e) { throw e; } catch (Exception e) { throw new PdfFontException("PDF_FONT_LOAD_FAILED", e); }
    }
    static final class PdfFontException extends Exception { final String code; PdfFontException(String code){super(code);this.code=code;} PdfFontException(String code,Throwable cause){super(code,cause);this.code=code;} }
}
