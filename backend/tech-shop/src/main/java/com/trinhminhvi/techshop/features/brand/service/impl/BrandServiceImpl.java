package com.trinhminhvi.techshop.features.brand.service.impl;

import com.trinhminhvi.techshop.exception.NotFoundException;
import com.trinhminhvi.techshop.exception.ConflictException;
import com.trinhminhvi.techshop.exception.ErrorCode;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.trinhminhvi.techshop.features.brand.dto.request.CreateBrandRequest;
import com.trinhminhvi.techshop.features.brand.dto.request.GetBrandsRequest;
import com.trinhminhvi.techshop.features.brand.dto.request.UpdateBrandRequest;
import com.trinhminhvi.techshop.features.brand.dto.response.BrandResponse;
import com.trinhminhvi.techshop.features.brand.entity.Brand;
import com.trinhminhvi.techshop.features.brand.mapper.BrandMapper;
import com.trinhminhvi.techshop.features.brand.repository.BrandRepository;
import com.trinhminhvi.techshop.features.brand.service.BrandService;
import com.trinhminhvi.techshop.common.PageableResponse;
import com.trinhminhvi.techshop.features.product.repository.ProductRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class BrandServiceImpl implements BrandService {

    private final BrandRepository brandRepository;
    private final ProductRepository productRepository;
    private final BrandMapper brandMapper;

    @Override
    @Transactional(readOnly = true)
    public PageableResponse<List<BrandResponse>> getAllBrands(Pageable pageable, GetBrandsRequest getBrandsRequest) {
        Page<Brand> pageBrands = brandRepository.searchBrands(
                getBrandsRequest.getSearch(),
                pageable);

        List<BrandResponse> listBrandResponses = pageBrands.getContent().stream()
                .map(brandMapper::toBrandResponse)
                .toList();

        return PageableResponse.<List<BrandResponse>>builder()
                .pageNum(getBrandsRequest.getPageNum())
                .pageSize(getBrandsRequest.getPageSize())
                .totalElements(pageBrands.getTotalElements())
                .totalPages(pageBrands.getTotalPages())
                .items(listBrandResponses)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public BrandResponse getBrandById(Integer id) {
        Brand brand = brandRepository.findById(id)
                .orElseThrow(() -> new NotFoundException(ErrorCode.BRAND_NOT_FOUND));

        return brandMapper.toBrandResponse(brand);
    }

    @Override
    @Transactional
    public BrandResponse createBrand(CreateBrandRequest request) {
        String trimmedName = request.getName() != null ? request.getName().trim() : "";

        if (brandRepository.existsByNameIgnoreCaseTrim(trimmedName)) {
            throw new ConflictException(ErrorCode.BRAND_NAME_ALREADY_EXISTS);
        }

        Brand brand = brandMapper.toBrand(request);
        brand.setName(trimmedName);

        Brand savedBrand = brandRepository.save(brand);
        return brandMapper.toBrandResponse(savedBrand);
    }

    @Override
    @Transactional
    public BrandResponse updateBrand(Integer id, UpdateBrandRequest request) {
        Brand brand = brandRepository.findById(id)
                .orElseThrow(() -> new NotFoundException(ErrorCode.BRAND_NOT_FOUND));

        String trimmedName = request.getName() != null ? request.getName().trim() : "";

        if (brandRepository.existsByNameIgnoreCaseTrimAndBrandIdNot(trimmedName, id)) {
            throw new ConflictException(ErrorCode.BRAND_NAME_ALREADY_EXISTS);
        }

        brandMapper.updateBrandFromRequest(request, brand);
        brand.setName(trimmedName);

        Brand updatedBrand = brandRepository.save(brand);
        return brandMapper.toBrandResponse(updatedBrand);
    }

    @Override
    @Transactional
    public void deleteBrand(Integer id) {
        Brand brand = brandRepository.findById(id)
                .orElseThrow(() -> new NotFoundException(ErrorCode.BRAND_NOT_FOUND));

        if (productRepository.existsByBrandBrandId(id)) {
            throw new ConflictException(ErrorCode.BRAND_CONTAINS_PRODUCTS_CANNOT_DELETE);
        }

        brandRepository.delete(brand);
    }
}
