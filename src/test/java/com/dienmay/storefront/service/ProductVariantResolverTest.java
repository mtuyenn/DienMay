package com.dienmay.storefront.service;

import com.dienmay.catalog.entity.Brand;
import com.dienmay.catalog.entity.Category;
import com.dienmay.catalog.entity.Product;
import com.dienmay.storefront.repository.PublicProductRepository;
import com.dienmay.storefront.service.ProductVariantResolver.VariantOption;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class ProductVariantResolverTest {
    private final PublicProductRepository products = mock(PublicProductRepository.class);
    private final ProductVariantResolver resolver = new ProductVariantResolver(products);

    private Product product(long id, String name, long price, long categoryId, Long brandId) {
        var product = new Product();
        ReflectionTestUtils.setField(product, "id", id);
        product.setName(name);
        product.setPrice(BigDecimal.valueOf(price));
        var category = new Category();
        ReflectionTestUtils.setField(category, "id", categoryId);
        product.setCategory(category);
        if (brandId != null) {
            var brand = new Brand();
            ReflectionTestUtils.setField(brand, "id", brandId);
            product.setBrand(brand);
        }
        return product;
    }

    @Test
    void siblingVariants_matchingPhones_excludesOtherFamiliesAndSortsByPriceThenId() {
        var current = product(4, "Model Pro 256GB", 12000000, 1, 8L);
        when(products.findActive(4L)).thenReturn(Optional.of(current));
        when(products.findAllActiveForShowcase()).thenReturn(List.of(
                product(1, "Model Pro 1TB", 15000000, 1, 8L),
                product(2, "MODEL  PRO 128 gb", 10000000, 1, 8L),
                product(3, "Model Pro 512GB", 12000000, 1, 8L),
                current,
                product(5, "Model Pro 128GB", 12000000, 1, 8L),
                product(6, "Model Pro 64GB", 5000000, 2, 8L),
                product(7, "Model Pro 32GB", 5000000, 1, 9L),
                product(8, "Model Pro Max 256GB", 16000000, 1, 8L),
                product(9, "Model Pro", 7000000, 1, 8L)));

        assertThat(resolver.siblingVariants(4L)).containsExactly(
                new VariantOption(2L, "128 GB", BigDecimal.valueOf(10000000), false),
                new VariantOption(3L, "512 GB", BigDecimal.valueOf(12000000), false),
                new VariantOption(4L, "256 GB", current.getPrice(), true),
                new VariantOption(1L, "1 TB", BigDecimal.valueOf(15000000), false));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "Máy lạnh Eco 1.5 HP | Máy lạnh Eco 2hp | 1.5 HP | 2 HP",
            "Tủ lạnh Eco 255 lit | Tủ lạnh Eco 300 lít | 255 lít | 300 lít",
            "Máy giặt Eco 8,5kg | Máy giặt Eco 10 KG | 8,5 kg | 10 kg",
            "Tivi Eco 43 INCH | Tivi Eco 55inch | 43 inch | 55 inch",
            "Laptop Eco 16GB 512GB | Laptop Eco 16GB 1TB | 512 GB | 1 TB"
    })
    void siblingVariants_multipleUnits_normalizesLastMeasureWithoutLosingFamily(
            String first, String second, String labelA, String labelB) {
        var current = product(1, first, 100, 1, null);
        when(products.findActive(1L)).thenReturn(Optional.of(current));
        when(products.findAllActiveForShowcase()).thenReturn(List.of(
                current, product(2, second, 200, 1, null), product(3, second, 50, 1, 8L)));
        assertThat(resolver.siblingVariants(1L)).extracting(VariantOption::label)
                .containsExactly(labelA, labelB);
    }

    @Test
    void siblingVariants_noOtherCapacity_hidesSelector() {
        var current = product(1, "Phone Mini 64GB", 9000000, 1, 8L);
        when(products.findActive(1L)).thenReturn(Optional.of(current));
        when(products.findAllActiveForShowcase()).thenReturn(List.of(
                current, product(2, "Phone Mini 64 GB", 9000000, 1, 8L)));
        assertThat(resolver.siblingVariants(1L)).isEmpty();
    }

    @Test
    void siblingVariants_missingOrUnmeasuredProduct_skipsCatalogScan() {
        when(products.findActive(1L)).thenReturn(Optional.empty());
        when(products.findActive(2L)).thenReturn(Optional.of(product(2, "Bộ sạc", 500000, 1, null)));
        assertThat(resolver.siblingVariants(null)).isEmpty();
        assertThat(resolver.siblingVariants(1L)).isEmpty();
        assertThat(resolver.siblingVariants(2L)).isEmpty();
        verify(products, never()).findAllActiveForShowcase();
    }
}
