package com.trinhminhvi.techshop.features.product.service.impl;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import com.trinhminhvi.techshop.util.TransactionalFiles;
import com.trinhminhvi.techshop.util.Money;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import com.trinhminhvi.techshop.features.brand.entity.Brand;
import com.trinhminhvi.techshop.features.brand.mapper.BrandMapper;
import com.trinhminhvi.techshop.features.brand.repository.BrandRepository;
import com.trinhminhvi.techshop.features.category.entity.Category;
import com.trinhminhvi.techshop.features.category.mapper.CategoryMapper;
import com.trinhminhvi.techshop.features.category.repository.CategoryRepository;
import com.trinhminhvi.techshop.common.PageableResponse;
import com.trinhminhvi.techshop.common.enums.ImageExtension;
import com.trinhminhvi.techshop.features.product.dto.request.CreateProductRequest;
import com.trinhminhvi.techshop.features.product.dto.request.CreateVariantAttributeRequest;
import com.trinhminhvi.techshop.features.product.dto.request.CreateVariantRequest;
import com.trinhminhvi.techshop.features.product.dto.request.GetProductsRequest;
import com.trinhminhvi.techshop.features.product.dto.request.UpdateProductRequest;
import com.trinhminhvi.techshop.features.product.dto.request.UpdateProductStatusRequest;
import com.trinhminhvi.techshop.features.product.dto.request.UpdateVariantRequest;
import com.trinhminhvi.techshop.features.product.dto.response.AttriubutesValueResponse;
import com.trinhminhvi.techshop.features.product.dto.response.CompareItemResponse;
import com.trinhminhvi.techshop.features.product.dto.response.CompareProductResponse;
import com.trinhminhvi.techshop.features.product.dto.response.ProductDetailForAdminResponse;
import com.trinhminhvi.techshop.features.product.dto.response.ProductDetailResponse;
import com.trinhminhvi.techshop.features.product.dto.response.ProductForAdminResponse;
import com.trinhminhvi.techshop.features.product.dto.response.ProductImageResponse;
import com.trinhminhvi.techshop.features.product.dto.response.ProductResponse;
import com.trinhminhvi.techshop.features.product.dto.response.ProductVariantResponse;
import com.trinhminhvi.techshop.features.product.entity.Attribute;
import com.trinhminhvi.techshop.features.product.entity.AttributeValue;
import com.trinhminhvi.techshop.features.product.entity.Product;
import com.trinhminhvi.techshop.features.product.entity.ProductImage;
import com.trinhminhvi.techshop.features.product.entity.ProductVariant;
import com.trinhminhvi.techshop.features.product.entity.VariantAttribute;
import com.trinhminhvi.techshop.features.product.entity.VariantAttributeId;
import com.trinhminhvi.techshop.features.product.mapper.ProductImageMapper;
import com.trinhminhvi.techshop.features.product.mapper.ProductMapper;
import com.trinhminhvi.techshop.features.product.mapper.ProductVariantMapper;
import com.trinhminhvi.techshop.features.product.repository.AttributeRepository;
import com.trinhminhvi.techshop.features.product.repository.AttributeValueRepository;
import com.trinhminhvi.techshop.features.product.repository.ProductImageRepository;
import com.trinhminhvi.techshop.features.product.repository.ProductRepository;
import com.trinhminhvi.techshop.features.product.repository.ProductVariantRepository;
import com.trinhminhvi.techshop.features.product.repository.VariantAttributeRepository;
import com.trinhminhvi.techshop.features.product.service.ProductService;
import com.trinhminhvi.techshop.features.review.repository.ReviewRepository;
import com.trinhminhvi.techshop.features.user.repository.UserRepository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ProductServiceImpl implements ProductService {

        private final ProductRepository productRepository;
        private final VariantAttributeRepository variantAttributeRepository;
        private final ProductVariantRepository productVariantRepository;
        private final ProductImageRepository productImageRepository;
        private final AttributeRepository attributeRepository;
        private final AttributeValueRepository attributeValueRepository;
        private final BrandRepository brandRepository;
        private final CategoryRepository categoryRepository;
        private final UserRepository userRepository;
        private final ReviewRepository reviewRepository;

        private final ProductMapper productMapper;
        private final BrandMapper brandMapper;
        private final CategoryMapper categoryMapper;
        private final ProductVariantMapper productVariantMapper;
        private final ProductImageMapper productImageMapper;

        @PersistenceContext
        private EntityManager entityManager;

        private static final String UPLOAD_DIR = "backend/tech-shop/src/main/resources/static/images/products";

        // Helper cho so sánh sản phẩm
        private CompareItemResponse buildCompareItem(Product product) {

                List<ProductVariant> variants = productVariantRepository
                                .findAllByProductWithAttributes(product);

                List<ProductImage> images = productImageRepository
                                .findAllByProduct(product);

                String thumbnail = images.stream()
                                .filter(ProductImage::isThumbnail)
                                .map(ProductImage::getImagePath)
                                .findFirst()
                                .orElse("/images/products/default.jpg");

                return CompareItemResponse.builder()
                                .productId(product.getProductId())
                                .name(product.getName())
                                .description(product.getDescription())
                                .basePrice(product.getBasePrice())
                                .brandResponse(brandMapper.toBrandResponse(product.getBrand()))
                                .categoryResponse(categoryMapper.toCategoryResponse(product.getCategory()))
                                .thumbnailImagePath(thumbnail)

                                .variants(
                                                variants.stream().map(v -> {

                                                        ProductVariantResponse response = productVariantMapper
                                                                        .toProductVariantResponse(v);

                                                        response.setAttributes(
                                                                        v.getVariantAttributes().stream()
                                                                                        .map(va -> AttriubutesValueResponse
                                                                                                        .builder()
                                                                                                        .name(va.getAttrValue()
                                                                                                                        .getAttribute()
                                                                                                                        .getName())
                                                                                                        .value(va.getAttrValue()
                                                                                                                        .getValue())
                                                                                                        .build())
                                                                                        .toList());

                                                        return response;

                                                }).toList())

                                .build();
        }

        // Helper dành cho thêm sản phẩm

        // Validate các thông tin requset tạo sản phẩm
        private void validateProduct(CreateProductRequest request) {

                String productName = request.getName().trim();

                if (productRepository.existsByNameIgnoreCaseTrim(productName)) {
                        throw new RuntimeException("Product name already exists.");
                }

                if (!brandRepository.existsById(request.getBrandId())) {
                        throw new RuntimeException("Brand not found.");
                }

                if (!categoryRepository.existsById(request.getCategoryId())) {
                        throw new RuntimeException("Category not found.");
                }

                if (Money.vnd(request.getBasePrice()).signum() <= 0) {
                        throw new RuntimeException("Base price must be greater than zero.");
                }
        }

        // validate các ảnh được gửi lên
        private void validateImages(
                        Integer thumbnailIndex,
                        List<MultipartFile> images) {

                if (images == null || images.size() < 2 || images.size() > 7) {
                        throw new RuntimeException("Product must have from 2 to 7 images.");
                }

                for (MultipartFile image : images) {

                        if (image.isEmpty()) {
                                throw new RuntimeException("Image cannot be empty.");
                        }

                        String filename = image.getOriginalFilename();

                        if (filename == null || !filename.contains(".")) {
                                throw new RuntimeException("Invalid image file.");
                        }

                        String extension = filename.substring(filename.lastIndexOf('.') + 1);

                        if (!ImageExtension.isSupported(extension)) {
                                throw new RuntimeException("Only jpg, jpeg, png and webp images are allowed.");
                        }
                }

                if (thumbnailIndex != null
                                && (thumbnailIndex < 0 || thumbnailIndex >= images.size())) {
                        throw new RuntimeException("Invalid thumbnail index.");
                }
        }

        private void validateVariantAttributes(
                        List<CreateVariantAttributeRequest> attributes) {

                if (attributes == null || attributes.isEmpty()) {
                        throw new RuntimeException("Variant must have at least one attribute.");
                }

                Set<String> attributeNames = new HashSet<>();

                for (CreateVariantAttributeRequest attribute : attributes) {

                        String attributeName = attribute.getAttributeName().trim().toLowerCase();

                        if (!attributeNames.add(attributeName)) {
                                throw new RuntimeException(
                                                "Duplicate attribute name: " + attribute.getAttributeName());
                        }
                }
        }

        private void validateVariant(CreateVariantRequest variant) {

                if (Money.vnd(variant.getPrice()).signum() <= 0) {
                        throw new RuntimeException("Variant price must be greater than zero.");
                }

                if (variant.getStock() < 0) {
                        throw new RuntimeException("Variant stock cannot be negative.");
                }

                validateVariantAttributes(variant.getAttributes());
        }

        private void validateVariants(
                        List<CreateVariantRequest> variants) {

                if (variants == null || variants.isEmpty()) {
                        throw new RuntimeException("Product must have at least one variant.");
                }

                for (CreateVariantRequest variant : variants) {
                        validateVariant(variant);
                }
        }

        private Product saveProduct(CreateProductRequest request) {

                Brand brand = brandRepository.findById(request.getBrandId())
                                .orElseThrow(() -> new RuntimeException("Brand not found."));

                Category category = categoryRepository.findById(request.getCategoryId())
                                .orElseThrow(() -> new RuntimeException("Category not found."));

                Product product = productMapper.toProduct(request);

                product.setName(request.getName().trim());
                product.setDescription(request.getDescription().trim());
                product.setBasePrice(Money.vnd(request.getBasePrice()));

                product.setBrand(brand);
                product.setCategory(category);

                return productRepository.save(product);
        }

        private List<ProductImage> uploadProductImages(
                        Product product,
                        List<MultipartFile> images,
                        Integer thumbnailIndex,
                        List<Path> savedFiles) {
                try {
                        Path uploadPath = Paths.get(UPLOAD_DIR);

                        // System.out.println("Working dir : " + Paths.get("").toAbsolutePath());
                        // System.out.println("Upload dir : " + uploadPath.toAbsolutePath());
                        // System.out.println("Exists : " + Files.exists(uploadPath));

                        if (!Files.exists(uploadPath)) {
                                Files.createDirectories(uploadPath);
                        }

                        List<ProductImage> productImages = new ArrayList<>();

                        for (int i = 0; i < images.size(); i++) {

                                MultipartFile imageFile = images.get(i);

                                String originalFilename = StringUtils.cleanPath(imageFile.getOriginalFilename());

                                String extension = originalFilename.substring(originalFilename.lastIndexOf('.'));

                                String uuidFileName = UUID.randomUUID() + extension;

                                Path filePath = uploadPath.resolve(uuidFileName);

                                Files.copy(
                                                imageFile.getInputStream(),
                                                filePath,
                                                StandardCopyOption.REPLACE_EXISTING);
                                TransactionalFiles.deleteOnRollback(filePath);

                                System.out.println("Saved file : " + filePath.toAbsolutePath());
                                System.out.println("File exists: " + Files.exists(filePath));

                                savedFiles.add(filePath);

                                ProductImage productImage = ProductImage.builder()
                                                .product(product)
                                                .imagePath("/images/products/" + uuidFileName)
                                                .isThumbnail(thumbnailIndex == null ? i == 0 : i == thumbnailIndex)
                                                .build();

                                productImages.add(productImage);
                        }

                        return productImageRepository.saveAll(productImages);
                } catch (IOException e) {
                        throw new RuntimeException("Upload product images failed.", e);
                }
        }

        private String generateSkuIfNeeded(String sku) {

                if (sku != null && !sku.isBlank()) {
                        return sku.trim();
                }

                return "SKU-" + UUID.randomUUID()
                                .toString()
                                .substring(0, 8)
                                .toUpperCase();
        }

        private AttributeValue getOrCreateAttributeValue(
                        CreateVariantAttributeRequest request) {

                String attributeName = request.getAttributeName().trim();
                String attributeValue = request.getAttributeValue().trim();

                Attribute attribute = attributeRepository
                                .findByNameIgnoreCase(attributeName)
                                .orElseGet(() -> attributeRepository.save(
                                                Attribute.builder()
                                                                .name(attributeName)
                                                                .build()));

                return attributeValueRepository
                                .findByAttributeAndValueIgnoreCase(attribute, attributeValue)
                                .orElseGet(() -> attributeValueRepository.save(
                                                AttributeValue.builder()
                                                                .attribute(attribute)
                                                                .value(attributeValue)
                                                                .build()));
        }

        private List<AttriubutesValueResponse> saveVariantAttributes(
                        ProductVariant variant,
                        List<CreateVariantAttributeRequest> attributeRequests) {

                List<AttriubutesValueResponse> responses = new ArrayList<>();

                for (CreateVariantAttributeRequest request : attributeRequests) {

                        AttributeValue attributeValue = getOrCreateAttributeValue(request);

                        VariantAttribute variantAttribute = VariantAttribute.builder()
                                        .id(VariantAttributeId.builder()
                                                        .variantId(variant.getVariantId())
                                                        .attrValueId(attributeValue.getAttrValueId())
                                                        .build())
                                        .variant(variant)
                                        .attrValue(attributeValue)
                                        .build();

                        variantAttributeRepository.save(variantAttribute);

                        responses.add(
                                        AttriubutesValueResponse.builder()
                                                        .name(attributeValue.getAttribute().getName())
                                                        .value(attributeValue.getValue())
                                                        .build());
                }

                return responses;
        }

        private List<ProductVariantResponse> saveProductVariants(
                        Product product,
                        List<CreateVariantRequest> variantRequests) {

                List<ProductVariantResponse> responses = new ArrayList<>();

                for (CreateVariantRequest variantRequest : variantRequests) {

                        ProductVariant variant = ProductVariant.builder()
                                        .product(product)
                                        .price(Money.vnd(variantRequest.getPrice()))
                                        .stock(variantRequest.getStock())
                                        .sku(generateSkuIfNeeded(variantRequest.getSku()))
                                        .build();

                        ProductVariant savedVariant = productVariantRepository.save(variant);

                        List<AttriubutesValueResponse> attributeResponses = saveVariantAttributes(savedVariant,
                                        variantRequest.getAttributes());

                        responses.add(
                                        ProductVariantResponse.builder()
                                                        .variantId(savedVariant.getVariantId())
                                                        .price(savedVariant.getPrice())
                                                        .stock(savedVariant.getStock())
                                                        .sku(savedVariant.getSku())
                                                        .attributes(attributeResponses)
                                                        .build());
                }

                return responses;
        }

        private void cleanupUploadedFiles(List<Path> savedFiles) {

                for (Path file : savedFiles) {
                        try {
                                Files.deleteIfExists(file);
                        } catch (IOException ex) {
                                ex.printStackTrace();
                        }
                }
        }

        private void validateCreateProduct(
                        CreateProductRequest request,
                        List<MultipartFile> images) {

                validateProduct(request);

                validateImages(
                                request.getThumbnailIndex(),
                                images);

                validateVariants(
                                request.getVariants());
        }

        // Helper dành cho update product
        private void validateProductName(
                        Integer productId,
                        String productName) {

                String trimmedName = productName.trim();

                if (productRepository.existsByNameIgnoreCaseAndProductIdNot(
                                trimmedName,
                                productId)) {

                        throw new RuntimeException("Product name already exists.");
                }
        }

        private void validateBrandAndCategory(
                        Integer brandId,
                        Integer categoryId) {

                if (!brandRepository.existsById(brandId)) {
                        throw new RuntimeException("Brand not found.");
                }

                if (!categoryRepository.existsById(categoryId)) {
                        throw new RuntimeException("Category not found.");
                }
        }

        private void validateImages(
                        List<String> existingImages,
                        List<MultipartFile> newImages,
                        String thumbnail) {

                int oldImageCount = existingImages == null ? 0 : existingImages.size();
                int newImageCount = newImages == null ? 0 : newImages.size();

                int totalImages = oldImageCount + newImageCount;

                if (existingImages != null && new HashSet<>(existingImages).size() != existingImages.size()) {
                        throw new RuntimeException("Duplicate existing images.");
                }

                if (totalImages < 2 || totalImages > 7) {
                        throw new RuntimeException("Product must have from 2 to 7 images.");
                }

                if (newImages != null) {
                        for (MultipartFile image : newImages) {

                                if (image.isEmpty()) {
                                        throw new RuntimeException("Image cannot be empty.");
                                }

                                String filename = image.getOriginalFilename();

                                if (filename == null || !filename.contains(".")) {
                                        throw new RuntimeException("Invalid image file.");
                                }

                                String extension = filename.substring(filename.lastIndexOf('.') + 1);

                                if (!ImageExtension.isSupported(extension)) {
                                        throw new RuntimeException("Only jpg, jpeg, png and webp images are allowed.");
                                }
                        }
                }

                if (thumbnail == null || thumbnail.isBlank()) {
                        throw new RuntimeException("Thumbnail is required.");
                }

                boolean validThumbnail = false;

                // thumbnail là ảnh cũ
                if (existingImages != null && existingImages.contains(thumbnail)) {
                        validThumbnail = true;
                }

                // thumbnail là ảnh mới (new_0, new_1,...)
                if (!validThumbnail && thumbnail.startsWith("new_")) {

                        try {
                                int index = Integer.parseInt(thumbnail.substring(4));

                                if (newImages != null && index >= 0 && index < newImages.size()) {
                                        validThumbnail = true;
                                }

                        } catch (NumberFormatException ignored) {
                        }
                }

                if (!validThumbnail) {
                        throw new RuntimeException("Invalid thumbnail.");
                }
        }

        private void validateVariant(
                        UpdateVariantRequest variant) {

                if (Money.vnd(variant.getPrice()).signum() <= 0) {
                        throw new RuntimeException("Variant price must be greater than zero.");
                }

                if (variant.getStock() < 0) {
                        throw new RuntimeException("Variant stock cannot be negative.");
                }
        }

        private void validateUpdateVariant(UpdateVariantRequest variant) {

                if (Money.vnd(variant.getPrice()).signum() <= 0) {
                        throw new RuntimeException("Variant price must be greater than zero.");
                }

                if (variant.getStock() < 0) {
                        throw new RuntimeException("Variant stock cannot be negative.");
                }

                validateVariantAttributes(variant.getAttributes());
        }

        private void validateUpdateVariants(
                        List<UpdateVariantRequest> variants) {

                if (variants == null || variants.isEmpty()) {
                        throw new RuntimeException("Product must have at least one variant.");
                }

                Set<Integer> variantIds = new HashSet<>();

                for (UpdateVariantRequest variant : variants) {

                        validateVariant(variant);

                        if (variant.getVariantId() != null
                                        && !variantIds.add(variant.getVariantId())) {

                                throw new RuntimeException("Duplicate variant id.");
                        }
                }
        }

        private void validateUpdateProduct(
                        Integer productId,
                        UpdateProductRequest request,
                        List<MultipartFile> newImages) {

                if (request.getBasePrice() == null || Money.vnd(request.getBasePrice()).signum() <= 0) {
                        throw new RuntimeException("Base price must be greater than zero.");
                }

                validateProductName(productId, request.getName());

                validateBrandAndCategory(
                                request.getBrandId(),
                                request.getCategoryId());

                validateImages(
                                request.getExistingImages(),
                                newImages,
                                request.getThumbnail());

                validateUpdateVariants(request.getVariants());
        }

        private void deleteImageFile(String imagePath) {

                if (imagePath == null || imagePath.isBlank()) {
                        return;
                }

                String fileName = Paths.get(imagePath).getFileName().toString();
                TransactionalFiles.deleteAfterCommit(Paths.get(UPLOAD_DIR).resolve(fileName));
        }

        // giống uploads ở trên create nhưng khác chổ xác định thumnail
        private List<ProductImage> uploadNewImages(
                        Product product,
                        List<MultipartFile> images,
                        List<Path> savedFiles) {

                if (images == null || images.isEmpty()) {
                        return new ArrayList<>();
                }

                try {

                        Path uploadPath = Paths.get(UPLOAD_DIR);

                        if (!Files.exists(uploadPath)) {
                                Files.createDirectories(uploadPath);
                        }

                        List<ProductImage> productImages = new ArrayList<>();

                        for (MultipartFile imageFile : images) {

                                String originalFilename = StringUtils.cleanPath(imageFile.getOriginalFilename());

                                String extension = originalFilename.substring(originalFilename.lastIndexOf('.'));

                                String uuidFileName = UUID.randomUUID() + extension;

                                Path filePath = uploadPath.resolve(uuidFileName);

                                Files.copy(
                                                imageFile.getInputStream(),
                                                filePath,
                                                StandardCopyOption.REPLACE_EXISTING);
                                TransactionalFiles.deleteOnRollback(filePath);

                                savedFiles.add(filePath);

                                ProductImage productImage = ProductImage.builder()
                                                .product(product)
                                                .imagePath("/images/products/" + uuidFileName)
                                                .isThumbnail(false)
                                                .build();

                                productImages.add(productImage);
                        }

                        return productImageRepository.saveAll(productImages);

                } catch (IOException e) {
                        throw new RuntimeException("Upload product images failed.", e);
                }
        }

        // cập nhật thumbnail
        private void updateThumbnail(
                        List<ProductImage> allImages,
                        List<ProductImage> uploadedImages,
                        String thumbnail) {

                // Reset tất cả
                allImages.forEach(image -> image.setThumbnail(false));

                // Thumbnail là ảnh mới
                if (thumbnail.startsWith("new_")) {

                        int index;

                        try {
                                index = Integer.parseInt(thumbnail.substring(4));
                        } catch (NumberFormatException e) {
                                throw new RuntimeException("Invalid thumbnail.");
                        }

                        if (index < 0 || index >= uploadedImages.size()) {
                                throw new RuntimeException("Invalid thumbnail.");
                        }

                        uploadedImages.get(index).setThumbnail(true);
                        return;
                }

                // Thumbnail là ảnh cũ
                for (ProductImage image : allImages) {

                        if (image.getImagePath().equals(thumbnail)) {
                                image.setThumbnail(true);
                                return;
                        }
                }

                throw new RuntimeException("Thumbnail not found.");
        }

        // Đồng bộ ảnh với cơ sở dữ liệu
        private List<ProductImage> syncProductImages(
                        Product product,
                        List<String> existingImages,
                        List<MultipartFile> newImages,
                        String thumbnail,
                        List<Path> savedFiles) {

                List<ProductImage> currentImages = productImageRepository.findAllByProduct(product);

                List<ProductImage> remainingImages = new ArrayList<>();

                // Giữ ảnh cũ, xóa ảnh không còn trong request
                for (ProductImage image : currentImages) {

                        if (existingImages != null
                                        && existingImages.contains(image.getImagePath())) {

                                image.setThumbnail(false);
                                remainingImages.add(image);

                        } else {

                                deleteImageFile(image.getImagePath());

                                productImageRepository.delete(image);
                        }
                }

                /*
                 * Upload ảnh mới
                 */
                List<ProductImage> uploadedImages = uploadNewImages(product, newImages, savedFiles);

                remainingImages.addAll(uploadedImages);

                /*
                 * Cập nhật thumbnail
                 */
                updateThumbnail(
                                remainingImages,
                                uploadedImages,
                                thumbnail);

                return productImageRepository.saveAll(remainingImages);
        }

        private void deleteRemovedVariants(
                        List<ProductVariant> currentVariants,
                        Set<Integer> requestVariantIds) {

                for (ProductVariant variant : currentVariants) {

                        if (!requestVariantIds.contains(variant.getVariantId())) {

                                variant.setIsActive(false);
                                productVariantRepository.save(variant);
                        }
                }
        }

        private void rebuildVariantAttributes(
                        ProductVariant variant,
                        List<CreateVariantAttributeRequest> requests) {

                variantAttributeRepository.deleteAllByVariant(variant);

                List<VariantAttribute> variantAttributes = new ArrayList<>();

                for (CreateVariantAttributeRequest request : requests) {

                        AttributeValue attributeValue = getOrCreateAttributeValue(request);

                        VariantAttribute variantAttribute = VariantAttribute.builder()
                                        .id(VariantAttributeId.builder()
                                                        .variantId(variant.getVariantId())
                                                        .attrValueId(attributeValue.getAttrValueId())
                                                        .build())
                                        .variant(variant)
                                        .attrValue(attributeValue)
                                        .build();

                        variantAttributes.add(variantAttribute);
                }

                variantAttributeRepository.saveAll(variantAttributes);

                variant.setVariantAttributes(variantAttributes);
        }

        private ProductVariant updateVariant(
                        ProductVariant variant,
                        UpdateVariantRequest request) {

                variant.setPrice(Money.vnd(request.getPrice()));
                variant.setStock(request.getStock());
                variant.setSku(generateSkuIfNeeded(request.getSku()));
                variant.setIsActive(true);

                ProductVariant savedVariant = productVariantRepository.save(variant);

                rebuildVariantAttributes(
                                savedVariant,
                                request.getAttributes());

                return savedVariant;
        }

        private ProductVariant createVariant(
                        Product product,
                        UpdateVariantRequest request) {

                ProductVariant variant = ProductVariant.builder()
                                .product(product)
                                .price(Money.vnd(request.getPrice()))
                                .stock(request.getStock())
                                .sku(generateSkuIfNeeded(request.getSku()))
                                .build();

                ProductVariant savedVariant = productVariantRepository.save(variant);

                rebuildVariantAttributes(
                                savedVariant,
                                request.getAttributes());

                return savedVariant;
        }

        // Đồng bộ variant với DB
        private List<ProductVariant> syncVariants(
                        Product product,
                        List<UpdateVariantRequest> requests) {

                List<ProductVariant> currentVariants = productVariantRepository
                                .findAllByProductForUpdate(product);

                Map<Integer, ProductVariant> currentVariantMap = currentVariants.stream()
                                .collect(Collectors.toMap(
                                                ProductVariant::getVariantId,
                                                Function.identity()));

                List<ProductVariant> result = new ArrayList<>();

                Set<Integer> requestVariantIds = new HashSet<>();

                for (UpdateVariantRequest request : requests) {

                        // Update
                        if (request.getVariantId() != null) {

                                ProductVariant variant = currentVariantMap.get(request.getVariantId());

                                if (variant == null) {
                                        throw new RuntimeException("Variant not found.");
                                }

                                updateVariant(variant, request);

                                result.add(variant);

                                requestVariantIds.add(variant.getVariantId());

                        }
                        // Create
                        else {

                                ProductVariant variant = createVariant(product, request);

                                result.add(variant);
                        }
                }

                deleteRemovedVariants(
                                currentVariants,
                                requestVariantIds);

                return result;
        }

        // Helper dành cho GET product admin & user

        private List<ProductVariantResponse> buildVariantResponses(
                        List<ProductVariant> variants) {

                return variants.stream()
                                .map(variant -> {

                                        ProductVariantResponse response = productVariantMapper
                                                        .toProductVariantResponse(variant);

                                        response.setAttributes(
                                                        variant.getVariantAttributes()
                                                                        .stream()
                                                                        .map(attribute -> AttriubutesValueResponse
                                                                                        .builder()
                                                                                        .name(attribute.getAttrValue()
                                                                                                        .getAttribute()
                                                                                                        .getName())
                                                                                        .value(attribute.getAttrValue()
                                                                                                        .getValue())
                                                                                        .build())
                                                                        .toList());

                                        return response;
                                })
                                .toList();
        }

        private List<ProductImageResponse> buildImageResponses(
                        List<ProductImage> images) {

                return images.stream()
                                .map(image -> ProductImageResponse.builder()
                                                .imagePath(image.getImagePath())
                                                .isThumbnail(image.isThumbnail())
                                                .build())
                                .toList();
        }

        private ProductDetailResponse buildProductDetailResponse(
                        Product product,
                        List<ProductVariant> variants,
                        List<ProductImage> images) {

                return ProductDetailResponse.builder()
                                .productId(product.getProductId())
                                .basePrice(product.getBasePrice())
                                .name(product.getName())
                                .description(product.getDescription())
                                .brandResponse(brandMapper.toBrandResponse(product.getBrand()))
                                .categoryResponse(categoryMapper.toCategoryResponse(product.getCategory()))
                                .images(buildImageResponses(images))
                                .variants(buildVariantResponses(variants))
                                .build();
        }

        private Map<Integer, String> getPageThumbnails(List<Product> products) {
                if (products.isEmpty()) {
                        return Map.of();
                }
                List<Integer> ids = products.stream().map(Product::getProductId).toList();
                Map<Integer, String> thumbnails = new java.util.HashMap<>();
                for (ProductImage image : productImageRepository.findThumbnailsByProductIds(ids)) {
                        thumbnails.putIfAbsent(image.getProduct().getProductId(), image.getImagePath());
                }
                return thumbnails;
        }

        @Override
        @Transactional(readOnly = true)
        public PageableResponse<List<ProductResponse>> getAllProductForCustomer(Pageable pageable,
                        GetProductsRequest getAllProductRequest) {
                System.out.println("====================================");
                System.out.println(getAllProductRequest.getBrandId());
                System.out.println(getAllProductRequest.getCategoryId());

                // Lấy tất cả category con nếu có categoryId
                Set<Integer> categoryIds = null;
                Integer categoryId = getAllProductRequest.getCategoryId();

                if (categoryId != null) {
                        List<Integer> allCategoryIds = categoryRepository.findAllCategoryIdsByParentId(categoryId);
                        if (!allCategoryIds.isEmpty()) {
                                categoryIds = new HashSet<>(allCategoryIds);
                        } else {
                                // Nếu không có category con nào, chỉ lấy categoryId gốc
                                categoryIds = Set.of(categoryId);
                        }
                }

                Page<Product> pageProducts = productRepository.searchProduct(
                                getAllProductRequest.getSearch(),
                                getAllProductRequest.getMinPrice(),
                                getAllProductRequest.getMaxPrice(),
                                getAllProductRequest.getBrandId(),
                                categoryIds, // Truyền Set<Integer> thay vì Integer
                                true,
                                pageable);

                Map<Integer, String> thumbnails = getPageThumbnails(pageProducts.getContent());
                List<ProductResponse> listProductResponse = pageProducts.getContent().stream()
                                .map(product -> {
                                        ProductResponse productResponse = productMapper.toProductResponse(product);
                                        productResponse.setThumbnailImagePath(thumbnails.getOrDefault(
                                                        product.getProductId(), "/images/products/default.jpg"));
                                        return productResponse;
                                })
                                .toList();

                return PageableResponse.<List<ProductResponse>>builder()
                                .pageNum(getAllProductRequest.getPageNum())
                                .pageSize(getAllProductRequest.getPageSize())
                                .totalElements(pageProducts.getTotalElements())
                                .totalPages(pageProducts.getTotalPages())
                                .items(listProductResponse)
                                .build();
        }

        @Override
        @Transactional(readOnly = true)
        public PageableResponse<List<ProductForAdminResponse>> getAllProductsForAdmin(
                        Pageable pageable,
                        GetProductsRequest request) {

                // Lấy tất cả category con nếu có categoryId
                Set<Integer> categoryIds = null;
                Integer categoryId = request.getCategoryId();

                if (categoryId != null) {
                        List<Integer> allCategoryIds = categoryRepository.findAllCategoryIdsByParentId(categoryId);
                        if (!allCategoryIds.isEmpty()) {
                                categoryIds = new HashSet<>(allCategoryIds);
                        } else {
                                // Nếu không có category con nào, chỉ lấy categoryId gốc
                                categoryIds = Set.of(categoryId);
                        }
                }

                String sortBy = "productId";
                String sortDir = "DESC";

                if (pageable.getSort() != null && pageable.getSort().isSorted()) {
                        // Lấy field sort đầu tiên
                        Sort.Order order = pageable.getSort().iterator().next();
                        sortBy = order.getProperty();
                        sortDir = order.getDirection().name();
                }

                Page<Product> pageProducts = productRepository.searchProduct(
                                request.getSearch(),
                                request.getMinPrice(),
                                request.getMaxPrice(),
                                request.getBrandId(),
                                categoryIds, // Truyền Set<Integer> thay vì Integer
                                request.getIsActive(),
                                pageable);

                Map<Integer, String> thumbnails = getPageThumbnails(pageProducts.getContent());
                List<ProductForAdminResponse> listProductForAdminResponse = pageProducts.getContent()
                                .stream()
                                .map(product -> {
                                        ProductForAdminResponse productResponse = productMapper
                                                        .toProductForAdminResponse(product);
                                        productResponse.setIsActive(product.getIsActive());
                                        productResponse.setThumbnailImagePath(
                                                        thumbnails.getOrDefault(product.getProductId(), "/images/products/default.jpg"));

                                        return productResponse;
                                })
                                .toList();

                return PageableResponse.<List<ProductForAdminResponse>>builder()
                                .pageNum(request.getPageNum())
                                .pageSize(request.getPageSize())
                                .totalElements(pageProducts.getTotalElements())
                                .totalPages(pageProducts.getTotalPages())
                                .items(listProductForAdminResponse)
                                .build();
        }

        @Override
        public ProductDetailResponse getProductByIdForCustomer(Integer id) {

                Product product = productRepository.findById(id)
                                .orElseThrow(() -> new RuntimeException("Product Not Found"));

                if (!product.getIsActive()) {
                        throw new RuntimeException("Product not found.");
                }

                List<ProductVariant> variants = productVariantRepository.findAllByProductWithAttributes(product);

                List<ProductImage> images = productImageRepository.findAllByProduct(product);

                return buildProductDetailResponse(
                                product,
                                variants,
                                images);
        }

        @Override
        public ProductDetailForAdminResponse getProductByIdForAdmin(Integer id) {

                Product product = productRepository.findById(id)
                                .orElseThrow(() -> new RuntimeException("Product Not Found"));

                List<ProductVariant> variants = productVariantRepository.findAllByProductWithAttributes(product);

                List<ProductImage> images = productImageRepository.findAllByProduct(product);

                ProductDetailResponse productDetailResponse = buildProductDetailResponse(
                                product,
                                variants,
                                images);
                return ProductDetailForAdminResponse.builder()
                                .productDetailResponse(productDetailResponse)
                                .isActive(product.getIsActive())
                                .build();

        }

        @Override
        @Transactional(readOnly = true)
        public CompareProductResponse compareProducts(
                        Integer productId1,
                        Integer productId2) {

                if (productId1.equals(productId2)) {
                        throw new RuntimeException("Cannot compare the same product.");
                }

                Product product1 = productRepository.findById(productId1)
                                .orElseThrow(() -> new RuntimeException("Product not found."));

                Product product2 = productRepository.findById(productId2)
                                .orElseThrow(() -> new RuntimeException("Product not found."));

                if (!product1.getCategory().getCategoryId()
                                .equals(product2.getCategory().getCategoryId())) {

                        throw new RuntimeException("Products must belong to the same category.");
                }

                return CompareProductResponse.builder()
                                .products(List.of(
                                                buildCompareItem(product1),
                                                buildCompareItem(product2)))
                                .build();
        }

        @Override
        @Transactional(rollbackFor = Exception.class)
        public ProductDetailForAdminResponse createProduct(CreateProductRequest request, List<MultipartFile> images) {

                List<Path> savedFiles = new ArrayList<>();

                try {

                        validateCreateProduct(request, images);

                        Product product = saveProduct(request);

                        uploadProductImages(
                                        product,
                                        images,
                                        request.getThumbnailIndex(),
                                        savedFiles);

                        saveProductVariants(
                                        product,
                                        request.getVariants());
                        entityManager.flush();
                        entityManager.clear();

                        return getProductByIdForAdmin(product.getProductId());

                } catch (Exception ex) {

                        cleanupUploadedFiles(savedFiles);
                        throw ex;
                }
        }

        @Override
        @Transactional
        public ProductDetailForAdminResponse updateProduct(
                        Integer productId,
                        UpdateProductRequest request,
                        List<MultipartFile> newImages) {

                List<Path> savedFiles = new ArrayList<>();

                try {

                        validateUpdateProduct(
                                        productId,
                                        request,
                                        newImages);

                        Product product = productRepository.findById(productId)
                                        .orElseThrow(() -> new RuntimeException("Product not found."));

                        if (request.getExistingImages() != null && !request.getExistingImages().isEmpty()) {
                                Set<String> currentImages = productImageRepository.findAllByProduct(product).stream()
                                                .map(ProductImage::getImagePath).collect(Collectors.toSet());
                                if (!currentImages.containsAll(request.getExistingImages())) {
                                        throw new RuntimeException("Existing image does not belong to product.");
                                }
                        }

                        Brand brand = brandRepository.findById(request.getBrandId())
                                        .orElseThrow(() -> new RuntimeException("Brand not found."));

                        Category category = categoryRepository.findById(request.getCategoryId())
                                        .orElseThrow(() -> new RuntimeException("Category not found."));

                        productMapper.updateProductFromRequest(request, product);
                        product.setBasePrice(Money.vnd(request.getBasePrice()));

                        product.setName(request.getName().trim());
                        product.setBrand(brand);
                        product.setCategory(category);

                        productRepository.save(product);

                        syncProductImages(
                                        product,
                                        request.getExistingImages(),
                                        newImages,
                                        request.getThumbnail(),
                                        savedFiles);

                        syncVariants(
                                        product,
                                        request.getVariants());

                        entityManager.flush();
                        entityManager.clear();

                        return getProductByIdForAdmin(productId);

                } catch (Exception ex) {

                        cleanupUploadedFiles(savedFiles);

                        throw ex;
                }
        }

        @Override
        @Transactional
        public ProductDetailForAdminResponse updateProductStatus(
                        Integer productId,
                        UpdateProductStatusRequest request) {

                Product product = productRepository.findById(productId)
                                .orElseThrow(() -> new RuntimeException("Product not found."));

                product.setIsActive(request.getIsActive());

                productRepository.save(product);

                entityManager.flush();
                entityManager.clear();

                return getProductByIdForAdmin(productId);
        }

}
