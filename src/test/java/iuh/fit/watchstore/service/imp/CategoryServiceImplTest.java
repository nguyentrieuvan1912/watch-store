package iuh.fit.watchstore.service.imp;

import iuh.fit.watchstore.entity.Category;
import iuh.fit.watchstore.exception.InvalidOperationException;
import iuh.fit.watchstore.exception.ResourceNotFoundException;
import iuh.fit.watchstore.repository.CategoryRepository;
import iuh.fit.watchstore.repository.ProductRepository;
import iuh.fit.watchstore.service.CategoryService;
import iuh.fit.watchstore.service.impl.CategoryServiceImpl;

import org.junit.jupiter.api.BeforeEach;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.util.List;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CategoryServiceImplTest {
    @Mock
    CategoryRepository categoryRepository;
    @Mock
    ProductRepository productRepository;
    CategoryService categoryService;

    @BeforeEach
    void setUp() {
        categoryService = new CategoryServiceImpl(
                categoryRepository,
                productRepository);
    }

    @Test
    void getAllCategories_returnsRepositoryList() {
        List<Category> list = List.of(Category.builder().id(1L).name("Men").build());
        when(categoryRepository.findAll()).thenReturn(list);
        assertSame(list, categoryService.getAllCategories());
    }

    @Test
    void getCategoryById_exists_returnsCategory() {
        Category c = Category.builder().id(2L).name("Women").build();
        when(categoryRepository.findById(2L)).thenReturn(Optional.of(c));
        assertSame(c, categoryService.getCategoryById(2L));
    }

    @Test
    void getCategoryById_missing_throwsNotFound() {
        when(categoryRepository.findById(404L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> categoryService.getCategoryById(404L));
    }

    @Test
    void createCategory_trimsNameAndSaves() {
        Category c = Category.builder().name("  Men  ").build();
        when(categoryRepository.existsByNameIgnoreCase("Men")).thenReturn(false);
        when(categoryRepository.save(c)).thenReturn(c);
        assertEquals("Men", categoryService.createCategory(c).getName());
        verify(categoryRepository).save(c);
    }

    @Test
    void createCategory_blankName_throwsInvalidOperation() {
        assertThrows(InvalidOperationException.class,
                () -> categoryService.createCategory(Category.builder().name("  ").build()));
        verify(categoryRepository, never()).save(any(Category.class));
    }

    @Test
    void createCategory_duplicateName_throwsInvalidOperation() {
        Category c = Category.builder().name("Men").build();
        when(categoryRepository.existsByNameIgnoreCase("Men")).thenReturn(true);
        assertThrows(InvalidOperationException.class, () -> categoryService.createCategory(c));
        verify(categoryRepository, never()).save(any(Category.class));
    }

    @Test
    void updateCategory_changesName() {
        Category existing = Category.builder().id(7L).name("Old").build();
        Category details = Category.builder().name(" New ").build();
        when(categoryRepository.findById(7L)).thenReturn(Optional.of(existing));
        when(categoryRepository.existsByNameIgnoreCaseAndIdNot("New", 7L)).thenReturn(false);
        when(categoryRepository.save(existing)).thenReturn(existing);
        assertEquals("New", categoryService.updateCategory(7L, details).getName());
    }

    @Test
    void updateCategory_duplicateName_throwsInvalidOperation() {
        Category existing = Category.builder().id(7L).name("Old").build();
        when(categoryRepository.findById(7L)).thenReturn(Optional.of(existing));
        when(categoryRepository.existsByNameIgnoreCaseAndIdNot("Men", 7L)).thenReturn(true);
        assertThrows(InvalidOperationException.class,
                () -> categoryService.updateCategory(7L, Category.builder().name("Men").build()));
    }

    @Test
    void deleteCategory_missing_throwsNotFound() {
        when(categoryRepository.existsById(9L)).thenReturn(false);
        assertThrows(ResourceNotFoundException.class, () -> categoryService.deleteCategory(9L));
        verify(categoryRepository, never()).deleteById(anyLong());
    }

    @Test
    void deleteCategory_hasProducts_throwsInvalidOperation() {
        when(categoryRepository.existsById(9L)).thenReturn(true);
        when(productRepository.existsByCategory_Id(9L)).thenReturn(true);
        assertThrows(InvalidOperationException.class, () -> categoryService.deleteCategory(9L));
        verify(categoryRepository, never()).deleteById(9L);
    }

    @Test
    void deleteCategory_unused_deletes() {
        when(categoryRepository.existsById(10L)).thenReturn(true);
        when(productRepository.existsByCategory_Id(10L)).thenReturn(false);
        categoryService.deleteCategory(10L);
        verify(categoryRepository).deleteById(10L);
    }
}
