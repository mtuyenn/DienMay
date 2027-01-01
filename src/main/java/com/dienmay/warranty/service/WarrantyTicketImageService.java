package com.dienmay.warranty.service;

import com.dienmay.inventory.service.PrivateEvidenceStorage;
import com.dienmay.common.exception.BusinessException;
import com.dienmay.common.exception.ResourceNotFoundException;
import com.dienmay.organization.entity.Employee;
import com.dienmay.sales.security.SalesActor;
import com.dienmay.warranty.entity.WarrantyTicket;
import com.dienmay.warranty.entity.WarrantyTicketImage;
import com.dienmay.warranty.repository.WarrantyTicketImageRepository;
import com.dienmay.warranty.repository.WarrantyTicketRepository;
import com.dienmay.sales.security.SalesAccess;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class WarrantyTicketImageService {
    private static final int MAX_IMAGES_PER_TICKET = 10;

    public record TicketImageView(Long id, String imageUrl, String caption, LocalDateTime createdAt) {}

    private final WarrantyTicketImageRepository images;
    private final WarrantyTicketRepository tickets;
    private final SalesAccess access;
    private final PrivateEvidenceStorage storage;

    public WarrantyTicketImageService(WarrantyTicketImageRepository images,
                                      WarrantyTicketRepository tickets,
                                      SalesAccess access,
                                      PrivateEvidenceStorage storage) {
        this.images = images;
        this.tickets = tickets;
        this.access = access;
        this.storage = storage;
    }

    @Transactional(readOnly = true)
    public List<TicketImageView> list(Long ticketId, SalesActor actor) {
        access.validate(actor);
        if (ticketId == null) return List.of();
        WarrantyTicket ticket = tickets.findById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy phiếu bảo hành."));
        // Tra cứu vòng đời xuyên chi nhánh không mở quyền xem ảnh và chú thích nội bộ.
        if (!com.dienmay.warranty.security.WarrantyReadPolicy.local(actor, ticket.getBranch().getId())) {
            return List.of();
        }
        return images.findByTicketIdOrderByIdAsc(ticketId).stream()
                .map(i -> new TicketImageView(i.getId(), "/staff/warranty/tickets/" + ticketId + "/images/" + i.getId(), i.getCaption(), i.getCreatedAt()))
                .toList();
    }

    @Transactional
    public int addAll(Long ticketId, List<MultipartFile> files, String caption, SalesActor actor) {
        Employee employee = access.validate(actor);
        WarrantyTicket ticket = tickets.findById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy phiếu bảo hành."));
        access.requireBranch(employee, ticket.getBranch().getId());
        if (files == null || files.stream().noneMatch(f -> f != null && !f.isEmpty())) {
            throw new BusinessException("Vui lòng chọn ít nhất 1 tệp ảnh hiện trạng hoặc bằng chứng lỗi.");
        }
        int existing = images.findByTicketIdOrderByIdAsc(ticketId).size();
        String cleanCaption = caption == null || caption.isBlank() ? null : caption.strip();
        if (cleanCaption != null && cleanCaption.length() > 150) {
            cleanCaption = cleanCaption.substring(0, 150);
        }
        int added = 0;
        for (MultipartFile file : files) {
            if (file == null || file.isEmpty()) continue;
            if (existing + added >= MAX_IMAGES_PER_TICKET) {
                throw new BusinessException("Mỗi phiếu bảo hành tối đa " + MAX_IMAGES_PER_TICKET + " ảnh đính kèm.");
            }
            String url = storage.storeWarrantyImage(ticketId, file).storageKey();
            WarrantyTicketImage img = new WarrantyTicketImage();
            img.setTicket(ticket);
            img.setImageUrl(url);
            img.setCaption(cleanCaption);
            img.setUploadedBy(employee.getId());
            img.setCreatedAt(LocalDateTime.now());
            images.save(img);
            added++;
        }
        return added;
    }

    @Transactional
    public void delete(Long ticketId, Long imageId, SalesActor actor) {
        Employee employee = access.validate(actor);
        WarrantyTicket ticket = tickets.findById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy phiếu bảo hành."));
        access.requireBranch(employee, ticket.getBranch().getId());
        WarrantyTicketImage img = images.findByIdAndTicketId(imageId, ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy ảnh đính kèm."));
        String oldUrl = img.getImageUrl();
        images.delete(img);
        storage.deleteAfterCommit(oldUrl);
    }

    public record ImageContent(byte[] bytes, String contentType) {}

    @Transactional(readOnly = true)
    public ImageContent load(Long ticketId, Long imageId, SalesActor actor) {
        Employee employee = access.validate(actor);
        WarrantyTicket ticket = tickets.findById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy phiếu bảo hành."));
        access.requireBranch(employee, ticket.getBranch().getId());
        WarrantyTicketImage image = images.findByIdAndTicketId(imageId, ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy ảnh đính kèm."));
        String key = image.getImageUrl();
        if (!key.startsWith("warranty/" + ticketId + "/"))
            throw new ResourceNotFoundException("Không tìm thấy ảnh đính kèm.");
        String type = key.endsWith(".png") ? "image/png" : key.endsWith(".webp") ? "image/webp" : "image/jpeg";
        return new ImageContent(storage.read(key), type);
    }
}
