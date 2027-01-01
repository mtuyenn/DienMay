package com.dienmay.inventory.service;

import com.dienmay.common.exception.BusinessException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

/**
 * Kho lưu trữ tệp nội bộ (private) tách biệt hoàn toàn với thư mục public /uploads/**.
 * Chỉ phục vụ qua Controller có kiểm tra RBAC + branch scope.
 */
@Service
public class PrivateEvidenceStorage {
    private static final Logger log = LoggerFactory.getLogger(PrivateEvidenceStorage.class);
    public static final long MAX_ATTACHMENT_BYTES = 5L * 1024 * 1024;
    public static final long MAX_SIGNATURE_BYTES = 512L * 1024;
    private static final String KEY_PATTERN = "^(receipts|signatures|warranty)/[0-9]+/[0-9a-f-]{36}\\.(jpg|png|webp|pdf)$";
    private final Path root;

    public record StoredFile(String storageKey, String contentType, long sizeBytes) {}

    public PrivateEvidenceStorage(
            @Value("${app.private-upload-dir:}") String privateUploadDir,
            @Value("${app.upload-dir:./uploads}") String publicUploadDir) {
        try {
            Path publicDir = Path.of(publicUploadDir).toAbsolutePath().normalize();
            Path dir = (privateUploadDir != null && !privateUploadDir.isBlank())
                ? Path.of(privateUploadDir).toAbsolutePath().normalize()
                : publicDir.resolveSibling("uploads-private");
            if (dir.startsWith(publicDir) || publicDir.startsWith(dir)) {
                throw new IllegalStateException("Thư mục lưu chứng từ nội bộ phải tách biệt hoàn toàn với thư mục public uploads.");
            }
            Files.createDirectories(dir);
            this.root = dir.toRealPath();
        } catch (IOException ex) {
            throw new IllegalStateException("Không thể khởi tạo thư mục lưu chứng từ nội bộ.", ex);
        }
    }

    public Path getRoot() {
        return root;
    }

    public StoredFile storeAttachment(Long receiptId, MultipartFile file, boolean allowPdf) {
        return storeAttachment("receipts", receiptId, file, allowPdf);
    }

    public StoredFile storeWarrantyImage(Long ticketId, MultipartFile file) {
        return storeAttachment("warranty", ticketId, file, false);
    }

    private StoredFile storeAttachment(String namespace, Long receiptId, MultipartFile file, boolean allowPdf) {
        if (file == null || file.isEmpty()) throw new BusinessException("Vui lòng chọn tệp đính kèm.");
        if (file.getSize() > MAX_ATTACHMENT_BYTES) throw new BusinessException("Dung lượng tệp tối đa 5MB.");
        byte[] bytes;
        try (InputStream in = file.getInputStream()) {
            bytes = in.readNBytes((int) MAX_ATTACHMENT_BYTES + 1);
        } catch (IOException ex) {
            throw new BusinessException("Không thể đọc nội dung tệp.");
        }
        if (bytes.length == 0) throw new BusinessException("Tệp đính kèm rỗng.");
        if (bytes.length > MAX_ATTACHMENT_BYTES) throw new BusinessException("Dung lượng tệp tối đa 5MB.");

        Detected detected = detectMagicBytes(bytes);
        if (detected == null || (!allowPdf && "application/pdf".equals(detected.contentType()))) {
            throw new BusinessException(allowPdf
                ? "Chỉ chấp nhận ảnh JPG, PNG, WEBP hoặc chứng từ PDF hợp lệ (kiểm tra theo nội dung thực tế)."
                : "Chỉ chấp nhận ảnh JPG, PNG hoặc WEBP hợp lệ (kiểm tra theo nội dung thực tế).");
        }
        String key = namespace + "/" + receiptId + "/" + UUID.randomUUID() + "." + detected.ext();
        writeWithRollbackCleanup(key, bytes);
        return new StoredFile(key, detected.contentType(), bytes.length);
    }

    public StoredFile storeSignaturePng(Long receiptId, String dataUrl) {
        if (dataUrl == null || !dataUrl.startsWith("data:image/png;base64,")) {
            throw new BusinessException("Dữ liệu chữ ký phải ở định dạng ảnh PNG hợp lệ.");
        }
        String base64 = dataUrl.substring("data:image/png;base64,".length()).trim();
        if (base64.isEmpty() || base64.length() > (int) (MAX_SIGNATURE_BYTES * 2)) {
            throw new BusinessException("Dữ liệu chữ ký không hợp lệ hoặc vượt quá 512KB.");
        }
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(base64);
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("Dữ liệu chữ ký Base64 không hợp lệ.");
        }
        if (bytes.length == 0 || bytes.length > MAX_SIGNATURE_BYTES) {
            throw new BusinessException("Kích thước chữ ký phải từ 1 byte đến 512KB.");
        }
        Detected detected = detectMagicBytes(bytes);
        if (detected == null || !"image/png".equals(detected.contentType())) {
            throw new BusinessException("Nội dung chữ ký không phải ảnh PNG hợp lệ.");
        }
        requireSignatureInk(bytes);
        String key = "signatures/" + receiptId + "/" + UUID.randomUUID() + ".png";
        writeWithRollbackCleanup(key, bytes);
        return new StoredFile(key, "image/png", bytes.length);
    }

    private void requireSignatureInk(byte[] png) {
        var reader = ImageIO.getImageReadersByFormatName("png").next();
        try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(png))) {
            reader.setInput(input, true, true);
            // Giới hạn trước khi giải nén. Khung ký trên phiếu dùng 420 × 140.
            if (reader.getWidth(0) > 2048 || reader.getHeight(0) > 1024) {
                throw new BusinessException("Kích thước ảnh chữ ký quá lớn.");
            }
            var image = reader.read(0);
            int ink = 0;
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    int argb = image.getRGB(x, y);
                    if ((argb >>> 24) > 32 && (argb & 0x00ffffff) != 0x00ffffff && ++ink >= 2) return;
                }
            }
            throw new BusinessException("Chữ ký trống. Vui lòng ký vào khung trước khi lưu.");
        } catch (IOException | IllegalArgumentException ex) {
            throw new BusinessException("Không đọc được ảnh chữ ký. Vui lòng ký lại.");
        } finally {
            reader.dispose();
        }
    }

    public byte[] read(String storageKey) {
        Path target = resolveSafe(storageKey);
        try {
            return Files.readAllBytes(target);
        } catch (IOException ex) {
            throw new BusinessException("Không thể đọc tệp từ kho lưu trữ nội bộ.");
        }
    }

    public void deleteAfterCommit(String storageKey) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCompletion(int status) {
                    if (status == STATUS_COMMITTED) deleteQuietly(storageKey);
                }
            });
        } else {
            deleteQuietly(storageKey);
        }
    }

    private void writeWithRollbackCleanup(String key, byte[] bytes) {
        Path target = resolveSafe(key);
        try {
            Files.createDirectories(target.getParent());
            Files.write(target, bytes, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        } catch (IOException ex) {
            deleteQuietly(key);
            throw new BusinessException("Không thể lưu tệp vào kho lưu trữ nội bộ.");
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCompletion(int status) {
                    if (status != STATUS_COMMITTED) deleteQuietly(key);
                }
            });
        }
    }

    private void deleteQuietly(String storageKey) {
        try {
            Files.deleteIfExists(resolveSafe(storageKey));
        } catch (Exception ex) {
            log.warn("Không thể xóa tệp nội bộ {}", storageKey, ex);
        }
    }

    Path resolveSafe(String storageKey) {
        if (storageKey == null || !storageKey.matches(KEY_PATTERN)) {
            throw new BusinessException("Khóa lưu trữ tệp không hợp lệ.");
        }
        Path target = root.resolve(storageKey).normalize();
        if (!target.startsWith(root)) {
            throw new BusinessException("Đường dẫn tệp vượt phạm vi lưu trữ nội bộ.");
        }
        return target;
    }

    private record Detected(String ext, String contentType) {}

    private Detected detectMagicBytes(byte[] d) {
        if (d.length >= 3 && (d[0] & 0xFF) == 0xFF && (d[1] & 0xFF) == 0xD8 && (d[2] & 0xFF) == 0xFF) {
            return new Detected("jpg", "image/jpeg");
        }
        if (d.length >= 8 && d[0] == (byte) 0x89 && d[1] == 0x50 && d[2] == 0x4E && d[3] == 0x47
                && d[4] == 0x0D && d[5] == 0x0A && d[6] == 0x1A && d[7] == 0x0A) {
            return new Detected("png", "image/png");
        }
        if (d.length >= 12 && d[0] == 'R' && d[1] == 'I' && d[2] == 'F' && d[3] == 'F'
                && d[8] == 'W' && d[9] == 'E' && d[10] == 'B' && d[11] == 'P') {
            return new Detected("webp", "image/webp");
        }
        if (d.length >= 5 && d[0] == '%' && d[1] == 'P' && d[2] == 'D' && d[3] == 'F' && d[4] == '-') {
            return new Detected("pdf", "application/pdf");
        }
        return null;
    }
}
