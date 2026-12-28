package com.trinhminhvi.techshop.features.product.search;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.trinhminhvi.techshop.features.brand.entity.Brand;
import com.trinhminhvi.techshop.features.brand.repository.BrandRepository;
import com.trinhminhvi.techshop.features.category.entity.Category;
import com.trinhminhvi.techshop.features.category.repository.CategoryRepository;
import com.trinhminhvi.techshop.features.product.repository.ProductImageRepository;
import com.trinhminhvi.techshop.features.product.repository.ProductRepository;
import com.trinhminhvi.techshop.features.product.repository.ProductSpecRepository;

@ExtendWith(MockitoExtension.class)
class ProductSearchServiceTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private ProductImageRepository productImageRepository;

    @Mock
    private ProductSpecRepository productSpecRepository;

    @Mock
    private BrandRepository brandRepository;

    @Mock
    private CategoryRepository categoryRepository;

    @InjectMocks
    private ProductSearchServiceImpl searchService;

    @Test
    void sanitizesEmptyLongAndSpecialCharQueries() {
        assertEquals("", VietnameseTextNormalizer.sanitizeQuery(null));
        assertEquals("", VietnameseTextNormalizer.sanitizeQuery("   "));
        String veryLong = "a".repeat(150);
        assertEquals(100, VietnameseTextNormalizer.sanitizeQuery(veryLong).length());

        when(productSpecRepository.findActiveSpecFacets(null)).thenReturn(List.of());
        var emptyRes = searchService.getSuggestions("   ");
        assertTrue(emptyRes.getProducts().isEmpty());
        assertTrue(emptyRes.getBrands().isEmpty());
        assertTrue(emptyRes.getCategories().isEmpty());
    }

    @Test
    void matchesVietnameseAccentInsensitiveAndHandlesDStroke() {
        assertTrue(VietnameseTextNormalizer.matchesNormalized("Màn hình Dell UltraSharp", "man hinh"));
        assertTrue(VietnameseTextNormalizer.matchesNormalized("Điện thoại thông minh", "dien thoai"));
        assertTrue(VietnameseTextNormalizer.matchesNormalized("Bàn phím cơ đẹp", "ban phim co dep"));
        assertTrue(VietnameseTextNormalizer.matchesNormalized("100% Cotton_Pro", "% cotton_pro"));
    }

    @Test
    void enforcesSuggestionLimitsAndReturnsActiveFacetGroups() {
        List<ProductRepository.ProductSearchRow> products = IntStream.rangeClosed(1, 12)
                .mapToObj(i -> searchRow(i, "Laptop Gaming Mẫu " + i, BigDecimal.valueOf(20_000_000L + i)))
                .toList();
        List<Brand> brands = IntStream.rangeClosed(1, 8)
                .mapToObj(i -> Brand.builder().brandId(i).name("Laptop Brand " + i).build())
                .toList();
        List<Category> categories = IntStream.rangeClosed(1, 8)
                .mapToObj(i -> Category.builder().categoryId(i).name("Laptop Cat " + i).build())
                .toList();

        when(productRepository.findActiveForSearch()).thenReturn(products);
        when(productImageRepository.findThumbnailsByProductIds(anyList())).thenReturn(List.of());
        when(brandRepository.findAll()).thenReturn(brands);
        when(categoryRepository.findAll()).thenReturn(categories);
        when(productSpecRepository.findActiveSpecFacets(null)).thenReturn(List.of(
                facetRow("RAM", "16GB", "16 GB", 5L),
                facetRow("RAM", "32GB", "32 GB", 2L),
                facetRow("GPU", "RTX 4060", "RTX 4060", 3L)
        ));

        var res = searchService.getSuggestions("laptop");

        assertEquals(ProductSearchServiceImpl.MAX_PRODUCT_SUGGESTIONS, res.getProducts().size());
        assertEquals(ProductSearchServiceImpl.MAX_BRAND_SUGGESTIONS, res.getBrands().size());
        assertEquals(ProductSearchServiceImpl.MAX_CATEGORY_SUGGESTIONS, res.getCategories().size());
        assertEquals(2, res.getFacets().size());
        assertEquals(2, res.getFacets().get("RAM").size());
        assertEquals(5L, res.getFacets().get("RAM").get(0).getCount());
    }

    private ProductRepository.ProductSearchRow searchRow(Integer id, String name, BigDecimal price) {
        return new ProductRepository.ProductSearchRow() {
            @Override public Integer getProductId() { return id; }
            @Override public String getName() { return name; }
            @Override public BigDecimal getBasePrice() { return price; }
        };
    }

    private ProductSpecRepository.SpecFacetRow facetRow(String key, String value, String norm, long count) {
        return new ProductSpecRepository.SpecFacetRow() {
            @Override public String getSpecKey() { return key; }
            @Override public String getSpecValue() { return value; }
            @Override public String getNormalizedValue() { return norm; }
            @Override public long getProductCount() { return count; }
        };
    }
}
