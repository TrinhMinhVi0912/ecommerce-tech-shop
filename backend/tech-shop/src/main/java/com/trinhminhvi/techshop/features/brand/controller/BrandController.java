package com.trinhminhvi.techshop.features.brand.controller;

import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.trinhminhvi.techshop.features.brand.dto.request.GetBrandsRequest;
import com.trinhminhvi.techshop.features.brand.dto.response.BrandResponse;
import com.trinhminhvi.techshop.features.brand.service.BrandService;
import com.trinhminhvi.techshop.common.ApiResponse;
import com.trinhminhvi.techshop.common.PageableResponse;

import lombok.RequiredArgsConstructor;


@RestController
@RequestMapping("/brands")
@CrossOrigin("*")
@RequiredArgsConstructor
public class BrandController {
    private final BrandService brandService;

    @GetMapping
    public ApiResponse<PageableResponse<List<BrandResponse>>> getAllBrands(
            @Validated GetBrandsRequest getBrandsRequest) {
        Sort sort = getBrandsRequest.getSortDir().equalsIgnoreCase("ASC")
                ? Sort.by(getBrandsRequest.getSortBy()).ascending()
                : Sort.by(getBrandsRequest.getSortBy()).descending();

        return ApiResponse.<PageableResponse<List<BrandResponse>>>builder()
                .success(true)
                .message("Get Brands Successfully")
                .data(brandService.getAllBrands(PageRequest.of(
                        getBrandsRequest.getPageNum() - 1,
                        getBrandsRequest.getPageSize(),
                        sort), getBrandsRequest))
                .build();
    }

    @GetMapping("/{id}")
    public ApiResponse<BrandResponse> getBrandById(@PathVariable Integer id) {
        return ApiResponse.<BrandResponse>builder()
                .success(true)
                .message("Get Detail Brand Successfully")
                .data(brandService.getBrandById(id))
                .build();
    }
}
