package com.dienmay.marketing;

import com.dienmay.common.exception.BusinessException;
import com.dienmay.marketing.dto.HeroBannerForm;
import com.dienmay.marketing.entity.HeroBanner;
import com.dienmay.marketing.repository.HeroBannerRepository;
import com.dienmay.marketing.service.HeroBannerService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class HeroBannerServiceTest {
    @TempDir Path tempDir;

    @Test
    void createToggleAndDelete_validBanner_persistsAndTogglesCleanly() {
        HeroBannerRepository repo = mock(HeroBannerRepository.class);
        HeroBannerService service = new HeroBannerService(repo, tempDir.toString());

        HeroBanner saved = new HeroBanner();
        saved.setBadgeText("SIÊU SALE");
        saved.setTitle("Tuần lễ điện máy");
        saved.setCtaLabel("Mua ngay");
        saved.setCtaUrl("/products");
        saved.setImageUrl("/uploads/test.jpg");
        saved.setSortOrder(1);
        saved.setActive(true);
        when(repo.saveAndFlush(any(HeroBanner.class))).thenReturn(saved);
        when(repo.findAllByActiveTrueOrderBySortOrderAscIdAsc()).thenReturn(List.of(saved));
        when(repo.findAllByOrderBySortOrderAscIdAsc()).thenReturn(List.of(saved));
        when(repo.findById(1L)).thenReturn(Optional.of(saved));

        HeroBannerForm form = new HeroBannerForm();
        form.setBadgeText("SIÊU SALE");
        form.setTitle("Tuần lễ điện máy");
        form.setSubtitle("Giảm đến 50%");
        form.setCtaLabel("Mua ngay");
        form.setCtaUrl("/products");
        form.setSortOrder(1);
        MockMultipartFile file = new MockMultipartFile("image", "banner.jpg", "image/jpeg", new byte[]{1, 2, 3});

        service.create(form, file);
        assertThat(service.activeBanners()).hasSize(1);
        assertThat(service.allBanners()).hasSize(1);

        service.toggleActive(1L);
        assertThat(saved.isActive()).isFalse();

        service.delete(1L);
        verify(repo).delete(saved);
    }

    @Test
    void create_invalidInputs_throwsBusinessException() {
        HeroBannerRepository repo = mock(HeroBannerRepository.class);
        HeroBannerService service = new HeroBannerService(repo, tempDir.toString());

        assertThatThrownBy(() -> service.create(null, null)).isInstanceOf(BusinessException.class);

        HeroBannerForm bad = new HeroBannerForm();
        bad.setBadgeText("A");
        bad.setTitle("T");
        assertThatThrownBy(() -> service.create(bad, null)).isInstanceOf(BusinessException.class);

        HeroBannerForm badFile = new HeroBannerForm();
        badFile.setBadgeText("HOT DEAL");
        badFile.setTitle("Khuyến mãi lớn");
        MockMultipartFile txt = new MockMultipartFile("image", "a.txt", "text/plain", new byte[]{1});
        assertThatThrownBy(() -> service.create(badFile, txt)).isInstanceOf(BusinessException.class);
    }
}
