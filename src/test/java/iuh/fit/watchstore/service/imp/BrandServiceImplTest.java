package iuh.fit.watchstore.service.imp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import iuh.fit.watchstore.entity.Brand;
import iuh.fit.watchstore.exception.InvalidOperationException;
import iuh.fit.watchstore.exception.ResourceNotFoundException;
import iuh.fit.watchstore.repository.BrandRepository;
import iuh.fit.watchstore.repository.ProductRepository;
import iuh.fit.watchstore.service.impl.BrandServiceImpl;

@ExtendWith(MockitoExtension.class)
public class BrandServiceImplTest {
    @Mock BrandRepository brandRepository;
    @Mock ProductRepository productRepository;
    @InjectMocks BrandServiceImpl brandService;

    @Test void getAllBrands_returnsRepositoryList() {
        List<Brand> list = List.of(Brand.builder().id(1L).name("Men").build());
        when(brandRepository.findAll()).thenReturn(list);
        assertSame(list, brandService.getAllBrands());
    }
    @Test void getBrandById_exists_returnsBrand() {
        Brand c = Brand.builder().id(2L).name("Women").build();
        when(brandRepository.findById(2L)).thenReturn(Optional.of(c));
        assertSame(c, brandService.getBrandById(2L));
    }
    @Test void getBrandById_missing_throwsNotFound() {
        when(brandRepository.findById(404L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> brandService.getBrandById(404L));
    }
    @Test void createBrand_trimsNameAndSaves() {
        Brand c = Brand.builder().name("  Men  ").build();
        when(brandRepository.existsByNameIgnoreCase("Men")).thenReturn(false);
        when(brandRepository.save(c)).thenReturn(c);
        assertEquals("Men", brandService.createBrand(c).getName());
        verify(brandRepository).save(c);
    }
    @Test void createBrand_blankName_throwsInvalidOperation() {
        assertThrows(InvalidOperationException.class, () -> brandService.createBrand(Brand.builder().name("  ").build()));
        verify(brandRepository, never()).save(any(Brand.class));
    }
    @Test void createBrand_duplicateName_throwsInvalidOperation() {
        Brand c = Brand.builder().name("Men").build();
        when(brandRepository.existsByNameIgnoreCase("Men")).thenReturn(true);
        assertThrows(InvalidOperationException.class, () -> brandService.createBrand(c));
        verify(brandRepository, never()).save(any(Brand.class));
    }
    @Test void updateBrand_changesName() {
        Brand existing = Brand.builder().id(7L).name("Old").build();
        Brand details = Brand.builder().name(" New ").build();
        when(brandRepository.findById(7L)).thenReturn(Optional.of(existing));
        when(brandRepository.existsByNameIgnoreCaseAndIdNot("New", 7L)).thenReturn(false);
        when(brandRepository.save(existing)).thenReturn(existing);
        assertEquals("New", brandService.updateBrand(7L, details).getName());
    }
    @Test void updateBrand_duplicateName_throwsInvalidOperation() {
        Brand existing = Brand.builder().id(7L).name("Old").build();
        when(brandRepository.findById(7L)).thenReturn(Optional.of(existing));
        when(brandRepository.existsByNameIgnoreCaseAndIdNot("Men", 7L)).thenReturn(true);
        assertThrows(InvalidOperationException.class, () -> brandService.updateBrand(7L, Brand.builder().name("Men").build()));
    }
    @Test void deleteBrand_missing_throwsNotFound() {
        when(brandRepository.existsById(9L)).thenReturn(false);
        assertThrows(ResourceNotFoundException.class, () -> brandService.deleteBrand(9L));
        verify(brandRepository, never()).deleteById(anyLong());
    }
    @Test void deleteBrand_hasProducts_throwsInvalidOperation() {
        when(brandRepository.existsById(9L)).thenReturn(true);
        when(productRepository.existsByBrand_Id(9L)).thenReturn(true);
        assertThrows(InvalidOperationException.class, () -> brandService.deleteBrand(9L));
        verify(brandRepository, never()).deleteById(9L);
    }
    @Test void deleteBrand_unused_deletes() {
        when(brandRepository.existsById(10L)).thenReturn(true);
        when(productRepository.existsByBrand_Id(10L)).thenReturn(false);
        brandService.deleteBrand(10L);
        verify(brandRepository).deleteById(10L);
    }
}
