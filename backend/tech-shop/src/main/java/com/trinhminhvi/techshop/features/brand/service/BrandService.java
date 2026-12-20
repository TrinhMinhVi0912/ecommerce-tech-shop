package com.trinhminhvi.techshop.features.brand.service;

import java.util.List;
import org.springframework.data.domain.Pageable;

import com.trinhminhvi.techshop.features.banner.dto.response.BannerResponse;
import com.trinhminhvi.techshop.features.brand.dto.request.CreateBrandRequest;
import com.trinhminhvi.techshop.features.brand.dto.request.GetBrandsRequest;
import com.trinhminhvi.techshop.features.brand.dto.request.UpdateBrandRequest;
import com.trinhminhvi.techshop.features.brand.dto.response.BrandResponse;
import com.trinhminhvi.techshop.common.PageableResponse;

public interface BrandService {

    PageableResponse<List<BrandResponse>> getAllBrands(Pageable pageable, GetBrandsRequest getBrandsRequest);

    BrandResponse getBrandById(Integer id);

    BrandResponse createBrand(CreateBrandRequest request);

    BrandResponse updateBrand(Integer id, UpdateBrandRequest request);

    void deleteBrand(Integer id);

}
