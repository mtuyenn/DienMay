package com.dienmay.catalog.service;

import com.dienmay.catalog.entity.Product;
import com.dienmay.catalog.entity.ProductImage;
import com.dienmay.catalog.repository.ProductImageRepository;
import com.dienmay.catalog.repository.ProductRepository;
import com.dienmay.common.exception.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;

@Service
public class ProductImageService {
    private static final Logger log = LoggerFactory.getLogger(ProductImageService.class);
    public record ImageItem(Long id, String imageUrl, int sortOrder) {}

    private final ProductImageRepository images;
    private final ProductRepository products;
    private final FileStorageService storage;

    public ProductImageService(ProductImageRepository images, ProductRepository products, FileStorageService storage) {
        this.images = images;
        this.products = products;
        this.storage = storage;
    }

    @Transactional(readOnly = true)
    public List<ImageItem> list(Long productId) {
        if (productId == null) return List.of();
        return images.findByProductIdOrderBySortOrderAscIdAsc(productId).stream()
                .map(i -> new ImageItem(i.getId(), i.getImageUrl(), i.getSortOrder()))
                .toList();
    }

    @Transactional
    public void addAll(Long productId, List<MultipartFile> files) {
        if (productId == null || files == null || files.isEmpty()) return;
        Product product = products.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy sản phẩm: " + productId));
        int nextOrder = images.findByProductIdOrderBySortOrderAscIdAsc(productId).size() + 1;
        for (MultipartFile file : files) {
            if (file == null || file.isEmpty()) continue;
            String url = storage.store(file);
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status != STATUS_COMMITTED) {
                        try { storage.delete(url); } catch (RuntimeException e) { log.error("Không thể xóa ảnh {}", url, e); }
                    }
                }
            });
            ProductImage img = new ProductImage();
            img.setProduct(product);
            img.setImageUrl(url);
            img.setSortOrder(nextOrder++);
            images.save(img);
        }
    }

    @Transactional
    public void delete(Long productId, Long imageId) {
        ProductImage img = images.findByIdAndProductId(imageId, productId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy ảnh sản phẩm."));
        String oldUrl = img.getImageUrl();
        images.delete(img);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_COMMITTED) {
                    try { storage.delete(oldUrl); } catch (RuntimeException e) { log.error("Không thể xóa ảnh {}", oldUrl, e); }
                }
            }
        });
    }
}
