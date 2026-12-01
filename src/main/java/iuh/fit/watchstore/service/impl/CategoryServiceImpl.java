package iuh.fit.watchstore.service.impl;

import iuh.fit.watchstore.entity.Category;
import iuh.fit.watchstore.exception.InvalidOperationException;
import iuh.fit.watchstore.exception.ResourceNotFoundException;
import iuh.fit.watchstore.repository.CategoryRepository;
import iuh.fit.watchstore.repository.ProductRepository;
import iuh.fit.watchstore.service.CategoryService;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class CategoryServiceImpl implements CategoryService {
    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;

    public CategoryServiceImpl(CategoryRepository categoryRepository, ProductRepository productRepository) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
    }

    @Override
    public List<Category> getAllCategories() {
        return categoryRepository.findAll();
    }

    @Override
    public Category getCategoryById(Long id) {
        return categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found with id: " + id));
    }

    @Override
    public Category createCategory(Category category) {
        String name = category.getName() != null ? category.getName().trim() : "";
        if (name.isEmpty()) {
            throw new InvalidOperationException("Vui lòng nhập tên danh mục!");
        }
        if (categoryRepository.existsByNameIgnoreCase(name)) {
            throw new InvalidOperationException("Tên danh mục \"" + name + "\" đã tồn tại!");
        }
        category.setName(name);
        return categoryRepository.save(category);
    }

    @Override
    public Category updateCategory(Long id, Category categoryDetails) {
        Category category = getCategoryById(id);
        String name = categoryDetails.getName() != null ? categoryDetails.getName().trim() : "";
        if (name.isEmpty()) {
            throw new InvalidOperationException("Vui lòng nhập tên danh mục!");
        }
        if (categoryRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new InvalidOperationException("Tên danh mục \"" + name + "\" đã tồn tại!");
        }
        category.setName(name);
        return categoryRepository.save(category);
    }

    @Override
    public void deleteCategory(Long id) {
        if (!categoryRepository.existsById(id)) {
            throw new ResourceNotFoundException("Không tìm thấy danh mục #" + id);
        }
        if (productRepository.existsByCategory_Id(id)) {
            throw new InvalidOperationException("Không thể xóa danh mục vì vẫn còn sản phẩm thuộc danh mục này!");
        }
        categoryRepository.deleteById(id);
    }
}
