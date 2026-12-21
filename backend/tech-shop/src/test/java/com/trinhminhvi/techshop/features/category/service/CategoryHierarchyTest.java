package com.trinhminhvi.techshop.features.category.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.Optional;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.trinhminhvi.techshop.features.category.dto.request.CreateCategoryRequest;
import com.trinhminhvi.techshop.features.category.dto.request.UpdateCategoryRequest;
import com.trinhminhvi.techshop.features.category.entity.Category;
import com.trinhminhvi.techshop.features.category.mapper.CategoryMapper;
import com.trinhminhvi.techshop.features.category.repository.CategoryRepository;
import com.trinhminhvi.techshop.features.category.service.impl.CategoryServiceImpl;
import com.trinhminhvi.techshop.features.product.repository.ProductRepository;

@ExtendWith(MockitoExtension.class)
class CategoryHierarchyTest {
    @Mock private CategoryRepository categories;
    @Mock private ProductRepository products;
    @Mock private CategoryMapper mapper;
    @InjectMocks private CategoryServiceImpl service;

    @Test
    void createRejectsDuplicateAfterTrimming() {
        when(categories.existsByNameIgnoreCaseTrim("Laptops")).thenReturn(true);
        var error = assertThrows(RuntimeException.class,
                () -> service.createCategory(CreateCategoryRequest.builder().name("  Laptops  ").build()));
        assertEquals("Category name already exists.", error.getMessage());
        verify(categories, never()).save(any());
    }

    @Test
    void createRejectsMissingParent() {
        var request = CreateCategoryRequest.builder().name("Laptops").parentId(9).build();
        when(mapper.toCategory(request)).thenReturn(Category.builder().build());
        when(categories.findById(9)).thenReturn(Optional.empty());
        var error = assertThrows(RuntimeException.class, () -> service.createCategory(request));
        assertEquals("Parent category not found.", error.getMessage());
        verify(categories, never()).save(any());
    }

    @Test
    void updateRejectsSelfAsParent() {
        when(categories.findById(1)).thenReturn(Optional.of(Category.builder().categoryId(1).build()));
        var request = UpdateCategoryRequest.builder().name("Root").parentId(1).build();
        var error = assertThrows(RuntimeException.class, () -> service.updateCategory(1, request));
        assertEquals("Category cannot be its own parent.", error.getMessage());
        verify(categories, never()).save(any());
    }

    @Test
    void updateRejectsDescendantAsParent() {
        var root = Category.builder().categoryId(1).build();
        var child = Category.builder().categoryId(2).category(root).build();
        var grandchild = Category.builder().categoryId(3).category(child).build();
        when(categories.findById(1)).thenReturn(Optional.of(root));
        when(categories.findById(3)).thenReturn(Optional.of(grandchild));
        when(categories.findAllCategoryIdsByParentId(1)).thenReturn(List.of(1, 2, 3));
        var request = UpdateCategoryRequest.builder().name("Root").parentId(3).build();
        var error = assertThrows(RuntimeException.class, () -> service.updateCategory(1, request));
        assertEquals("Category cannot be a child of its own subcategory.", error.getMessage());
        assertNull(root.getCategory());
        verify(categories, never()).save(any());
    }

    @Test
    void updateCanMoveCategoryToRoot() {
        var parent = Category.builder().categoryId(1).build();
        var child = Category.builder().categoryId(2).category(parent).build();
        when(categories.findById(2)).thenReturn(Optional.of(child));
        when(categories.save(child)).thenReturn(child);
        service.updateCategory(2, UpdateCategoryRequest.builder().name("  Gaming  ").build());
        assertNull(child.getCategory());
        assertEquals("Gaming", child.getName());
        verify(categories).save(child);
    }

    @Test
    void deleteRejectsCategoryWithChildren() {
        when(categories.findById(1)).thenReturn(Optional.of(Category.builder().categoryId(1).build()));
        when(categories.existsByCategoryCategoryId(1)).thenReturn(true);
        var error = assertThrows(RuntimeException.class, () -> service.deleteCategory(1));
        assertEquals("Category has child categories. Cannot delete.", error.getMessage());
        verify(categories, never()).delete(any());
        verifyNoInteractions(products);
    }

    @Test
    void deleteRejectsCategoryWithProducts() {
        when(categories.findById(1)).thenReturn(Optional.of(Category.builder().categoryId(1).build()));
        when(products.existsByCategoryCategoryId(1)).thenReturn(true);
        var error = assertThrows(RuntimeException.class, () -> service.deleteCategory(1));
        assertEquals("Category contains products. Cannot delete.", error.getMessage());
        verify(categories, never()).delete(any());
    }

    @Test
    void deleteRemovesLeafWithoutProducts() {
        var category = Category.builder().categoryId(1).build();
        when(categories.findById(1)).thenReturn(Optional.of(category));
        service.deleteCategory(1);
        verify(categories).delete(category);
    }
}
