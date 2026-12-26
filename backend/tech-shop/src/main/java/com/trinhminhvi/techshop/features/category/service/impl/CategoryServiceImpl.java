package com.trinhminhvi.techshop.features.category.service.impl;

import com.trinhminhvi.techshop.exception.NotFoundException;
import com.trinhminhvi.techshop.exception.ConflictException;
import com.trinhminhvi.techshop.exception.ErrorCode;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.trinhminhvi.techshop.features.category.dto.request.CreateCategoryRequest;
import com.trinhminhvi.techshop.features.category.dto.request.GetCategoriesRequest;
import com.trinhminhvi.techshop.features.category.dto.request.UpdateCategoryRequest;
import com.trinhminhvi.techshop.features.category.dto.response.CategoryResponse;
import com.trinhminhvi.techshop.features.category.entity.Category;
import com.trinhminhvi.techshop.features.category.mapper.CategoryMapper;
import com.trinhminhvi.techshop.features.category.repository.CategoryRepository;
import com.trinhminhvi.techshop.features.category.service.CategoryService;
import com.trinhminhvi.techshop.common.PageableResponse;
import com.trinhminhvi.techshop.features.product.repository.ProductRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class CategoryServiceImpl implements CategoryService {

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final CategoryMapper categoryMapper;

    @Override
    @Transactional(readOnly = true)
    public PageableResponse<List<CategoryResponse>> getAllCategories(Pageable pageable, GetCategoriesRequest getCategoriesRequest) {
        Page<Category> pageCategories = categoryRepository.searchCategories(
                getCategoriesRequest.getSearch(),
                getCategoriesRequest.getParentId(),
                pageable);

        List<CategoryResponse> listCategoryResponses = pageCategories.getContent().stream()
                .map(categoryMapper::toCategoryResponse)
                .toList();

        return PageableResponse.<List<CategoryResponse>>builder()
                .pageNum(getCategoriesRequest.getPageNum())
                .pageSize(getCategoriesRequest.getPageSize())
                .totalElements(pageCategories.getTotalElements())
                .totalPages(pageCategories.getTotalPages())
                .items(listCategoryResponses)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public CategoryResponse getCategoryById(Integer id) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new NotFoundException(ErrorCode.CATEGORY_NOT_FOUND));

        return categoryMapper.toCategoryResponse(category);
    }

    @Override
    @Transactional
    public CategoryResponse createCategory(CreateCategoryRequest request) {
        String trimmedName = request.getName() != null ? request.getName().trim() : "";

        if (categoryRepository.existsByNameIgnoreCaseTrim(trimmedName)) {
            throw new ConflictException(ErrorCode.CATEGORY_NAME_ALREADY_EXISTS);
        }

        Category category = categoryMapper.toCategory(request);
        category.setName(trimmedName);

        if (request.getParentId() != null) {
            Category parentCategory = categoryRepository.findById(request.getParentId())
                    .orElseThrow(() -> new NotFoundException(ErrorCode.PARENT_CATEGORY_NOT_FOUND));
            category.setCategory(parentCategory);
        }

        Category savedCategory = categoryRepository.save(category);
        return categoryMapper.toCategoryResponse(savedCategory);
    }

    @Override
    @Transactional
    public CategoryResponse updateCategory(Integer id, UpdateCategoryRequest request) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new NotFoundException(ErrorCode.CATEGORY_NOT_FOUND));

        String trimmedName = request.getName() != null ? request.getName().trim() : "";

        if (categoryRepository.existsByNameIgnoreCaseTrimAndCategoryIdNot(trimmedName, id)) {
            throw new ConflictException(ErrorCode.CATEGORY_NAME_ALREADY_EXISTS);
        }

        if (request.getParentId() != null) {
            if (request.getParentId().equals(id)) {
                throw new ConflictException(ErrorCode.CATEGORY_CANNOT_BE_ITS_OWN_PARENT);
            }
            Category parentCategory = categoryRepository.findById(request.getParentId())
                    .orElseThrow(() -> new NotFoundException(ErrorCode.PARENT_CATEGORY_NOT_FOUND));

            if (categoryRepository.findAllCategoryIdsByParentId(id).contains(request.getParentId())) {
                throw new ConflictException(ErrorCode.CATEGORY_CANNOT_BE_A_CHILD_OF_ITS_OWN_SUBCATEGORY);
            }

            category.setCategory(parentCategory);
        } else {
            category.setCategory(null);
        }

        categoryMapper.updateCategoryFromRequest(request, category);
        category.setName(trimmedName);

        Category updatedCategory = categoryRepository.save(category);
        return categoryMapper.toCategoryResponse(updatedCategory);
    }

    @Override
    @Transactional
    public void deleteCategory(Integer id) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new NotFoundException(ErrorCode.CATEGORY_NOT_FOUND));

        if (categoryRepository.existsByCategoryCategoryId(id)) {
            throw new ConflictException(ErrorCode.CATEGORY_HAS_CHILD_CATEGORIES_CANNOT_DELETE);
        }

        if (productRepository.existsByCategoryCategoryId(id)) {
            throw new ConflictException(ErrorCode.CATEGORY_CONTAINS_PRODUCTS_CANNOT_DELETE);
        }

        categoryRepository.delete(category);
    }
}
