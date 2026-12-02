package iuh.fit.watchstore.dto;

import iuh.fit.watchstore.entity.Product;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.text.DecimalFormat;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProductSummaryDto {
    private Long id;
    private String name;
    private String model;
    private Long brandId;
    private String brandName;
    private Long categoryId;
    private String categoryName;
    private String gender;
    private String movement;
    private String caseMaterial;
    private String strapMaterial;
    private String waterResistance;
    private String warranty;
    private Double price;
    private String formattedPrice;
    private String formattedOldPrice;
    private String image;
    private Integer stock;
    private String description;
    private Boolean status;

    public static ProductSummaryDto fromEntity(Product p) {
        if (p == null) {
            return null;
        }
        DecimalFormat formatter = new DecimalFormat("#,###");
        double priceVal = p.getPrice() != null ? p.getPrice() : 0.0;
        return ProductSummaryDto.builder()
                .id(p.getId())
                .name(p.getName())
                .model(p.getModel())
                .brandId(p.getBrand() != null ? p.getBrand().getId() : null)
                .brandName(p.getBrand() != null && p.getBrand().getName() != null ? p.getBrand().getName() : "LUXURY WATCH")
                .categoryId(p.getCategory() != null ? p.getCategory().getId() : null)
                .categoryName(p.getCategory() != null ? p.getCategory().getName() : null)
                .gender(p.getGender() != null ? p.getGender() : "Unisex")
                .movement(p.getMovement() != null && !p.getMovement().isBlank() ? p.getMovement() : "Automatic")
                .caseMaterial(p.getCaseMaterial())
                .strapMaterial(p.getStrapMaterial())
                .waterResistance(p.getWaterResistance() != null && !p.getWaterResistance().isBlank() ? p.getWaterResistance() : "50M")
                .warranty(p.getWarranty())
                .price(priceVal)
                .formattedPrice(formatter.format(priceVal) + " ₫")
                .formattedOldPrice(formatter.format(priceVal * 1.18) + " ₫")
                .image(p.getImage())
                .stock(p.getStock() != null ? p.getStock() : 0)
                .description(p.getDescription())
                .status(p.getStatus())
                .build();
    }
}
