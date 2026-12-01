package iuh.fit.watchstore.service.impl;

import iuh.fit.watchstore.entity.Brand;
import iuh.fit.watchstore.exception.InvalidOperationException;
import iuh.fit.watchstore.exception.ResourceNotFoundException;
import iuh.fit.watchstore.repository.BrandRepository;
import iuh.fit.watchstore.repository.ProductRepository;
import iuh.fit.watchstore.service.BrandService;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class BrandServiceImpl implements BrandService {
    private final BrandRepository brandRepository;
    private final ProductRepository productRepository;

    public BrandServiceImpl(BrandRepository brandRepository, ProductRepository productRepository) {
        this.brandRepository = brandRepository;
        this.productRepository = productRepository;
    }

    @Override
    public List<Brand> getAllBrands() {
        return brandRepository.findAll();
    }

    @Override
    public Brand getBrandById(Long id) {
        return brandRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Brand not found with id: " + id));
    }

    @Override
    public Brand createBrand(Brand brand) {
        String name = brand.getName() != null ? brand.getName().trim() : "";
        if (name.isEmpty()) {
            throw new InvalidOperationException("Vui lòng nhập tên thương hiệu!");
        }
        if (brandRepository.existsByNameIgnoreCase(name)) {
            throw new InvalidOperationException("Tên thương hiệu \"" + name + "\" đã tồn tại!");
        }
        brand.setName(name);
        return brandRepository.save(brand);
    }

    @Override
    public Brand updateBrand(Long id, Brand brandDetails) {
        Brand brand = getBrandById(id);
        String name = brandDetails.getName() != null ? brandDetails.getName().trim() : "";
        if (name.isEmpty()) {
            throw new InvalidOperationException("Vui lòng nhập tên thương hiệu!");
        }
        if (brandRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new InvalidOperationException("Tên thương hiệu \"" + name + "\" đã tồn tại!");
        }
        brand.setName(name);
        return brandRepository.save(brand);
    }

    @Override
    public void deleteBrand(Long id) {
        if (!brandRepository.existsById(id)) {
            throw new ResourceNotFoundException("Không tìm thấy thương hiệu #" + id);
        }
        if (productRepository.existsByBrand_Id(id)) {
            throw new InvalidOperationException("Không thể xóa thương hiệu vì vẫn còn sản phẩm thuộc thương hiệu này!");
        }
        brandRepository.deleteById(id);
    }
}
