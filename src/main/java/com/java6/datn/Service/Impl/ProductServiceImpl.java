package com.java6.datn.Service.Impl;

import com.java6.datn.DTO.ProductDTO;
import com.java6.datn.DTO.ProductImageDTO;
import com.java6.datn.DTO.ProductSizeDTO;
import com.java6.datn.Entity.Category;
import com.java6.datn.Entity.Product;
import com.java6.datn.Entity.ProductSize;
import com.java6.datn.Mapper.ProductMapper;
import com.java6.datn.Repository.CategoryRepository;
import com.java6.datn.Repository.ProductRepository;
import com.java6.datn.Repository.ProductSizeRepository;
import com.java6.datn.Service.ProductService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
public class ProductServiceImpl implements ProductService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final ProductMapper productMapper;
    private final ProductSizeRepository productSizeRepository;

    
    public ProductServiceImpl(ProductRepository productRepository,
                              CategoryRepository categoryRepository,
                              ProductMapper productMapper,
                              ProductSizeRepository productSizeRepository) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.productMapper = productMapper;
        this.productSizeRepository = productSizeRepository;
    }

    // ================= HELPER METHOD =================
    private ProductDTO mapProductWithSizes(Product product) {
        ProductDTO dto = productMapper.toDTO(product);

        // Load sizes
        List<ProductSize> sizes = productSizeRepository.findByProduct_ProductID(product.getProductID());
        List<ProductSizeDTO> sizeDTOs = sizes.stream().map(s -> {
            ProductSizeDTO psDTO = new ProductSizeDTO();
            psDTO.setProductSizeID(s.getProductSizeID());
            psDTO.setSize(s.getSize());
            psDTO.setStock(s.getStock());
            return psDTO;
        }).collect(Collectors.toList());
        dto.setProductSizes(sizeDTOs);

        // Tổng stock
        int totalStock = sizeDTOs.stream().mapToInt(ProductSizeDTO::getStock).sum();
        dto.setTotalStock(totalStock);

        // Ảnh đầu tiên
        if (dto.getProductImages() != null && !dto.getProductImages().isEmpty()) {
            dto.setImage(dto.getProductImages().get(0).getImageUrl());
        }

        // Category name
        if (product.getCategory() != null) {
            dto.setCategoryName(product.getCategory().getName());
        }

        return dto;
    }

    // ================= CRUD =================
    @Override
    public List<ProductDTO> getAllProducts() {
        return productRepository.findAll().stream()
                .map(this::mapProductWithSizes)
                .collect(Collectors.toList());
    }

    @Override
    public ProductDTO getProductById(Integer id) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Product not found"));
        return mapProductWithSizes(product);
    }

    @Override
    public ProductDTO createProduct(ProductDTO productDTO) {
        Product product = productMapper.toEntity(productDTO);

        if (productDTO.getCategoryID() != null) {
            Category category = categoryRepository.findById(productDTO.getCategoryID())
                    .orElseThrow(() -> new RuntimeException("Category not found"));
            product.setCategory(category);
        }

        if (productDTO.getOldPrice() == null) product.setOldPrice(productDTO.getPrice());

        Product savedProduct = productRepository.save(product);

        // Save ProductSizes
        if (productDTO.getProductSizes() != null) {
            for (ProductSizeDTO sizeDTO : productDTO.getProductSizes()) {
                ProductSize ps = new ProductSize();
                ps.setProduct(savedProduct);
                ps.setSize(sizeDTO.getSize());
                ps.setStock(sizeDTO.getStock());
                productSizeRepository.save(ps);
            }
        }

        return mapProductWithSizes(savedProduct);
    }

    @Override
    public ProductDTO updateProduct(Integer id, ProductDTO productDTO) {
        Product existing = productRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Product not found"));

        existing.setName(productDTO.getName());
        existing.setDescription(productDTO.getDescription());
        existing.setPrice(productDTO.getPrice());
        existing.setOldPrice(existing.getPrice());

        if (productDTO.getCategoryID() != null) {
            Category category = categoryRepository.findById(productDTO.getCategoryID())
                    .orElseThrow(() -> new RuntimeException("Category not found"));
            existing.setCategory(category);
        }

        Product saved = productRepository.save(existing);

        // Delete old sizes
        List<ProductSize> oldSizes = productSizeRepository.findByProduct_ProductID(saved.getProductID());
        productSizeRepository.deleteAll(oldSizes);

        // Save new sizes
        if (productDTO.getProductSizes() != null) {
            for (ProductSizeDTO sizeDTO : productDTO.getProductSizes()) {
                ProductSize ps = new ProductSize();
                ps.setProduct(saved);
                ps.setSize(sizeDTO.getSize());
                ps.setStock(sizeDTO.getStock());
                productSizeRepository.save(ps);
            }
        }

        return mapProductWithSizes(saved);
    }

    @Override
    public void deleteProduct(Integer id) {
        List<ProductSize> oldSizes = productSizeRepository.findByProduct_ProductID(id);
        productSizeRepository.deleteAll(oldSizes);
        productRepository.deleteById(id);
    }

    // ================= HOMEPAGE METHODS =================
    @Override
    public List<ProductDTO> getBestSellers(int limit) {
        return productRepository.findAll().stream()
                .sorted((p1, p2) -> p2.getPrice().compareTo(p1.getPrice()))
                .limit(limit)
                .map(this::mapProductWithSizes)
                .collect(Collectors.toList());
    }

    @Override
    public List<ProductDTO> getNewArrivals(int limit) {
        return productRepository.findAll().stream()
                .sorted((p1, p2) -> p2.getProductID().compareTo(p1.getProductID()))
                .limit(limit)
                .map(this::mapProductWithSizes)
                .collect(Collectors.toList());
    }

    @Override
    public List<ProductDTO> getHotSales(int limit) {
        return productRepository.findAll().stream()
                .filter(p -> p.getOldPrice() != null && p.getOldPrice().compareTo(p.getPrice()) > 0)
                .limit(limit)
                .map(this::mapProductWithSizes)
                .collect(Collectors.toList());
    }

    @Override
    public ProductDTO getFeaturedProduct() {
        return productRepository.findAll().stream()
                .max((p1, p2) -> p1.getPrice().compareTo(p2.getPrice()))
                .map(this::mapProductWithSizes)
                .orElse(null);
    }

    // ================= SEARCH METHODS =================
    @Override
    public List<ProductDTO> searchProducts(String query) {
        if (query == null || query.trim().isEmpty()) return getAllProducts();
        String q = query.toLowerCase();
        return productRepository.findAll().stream()
                .filter(p -> (p.getName() != null && p.getName().toLowerCase().contains(q)) ||
                             (p.getDescription() != null && p.getDescription().toLowerCase().contains(q)) ||
                             (p.getCategory() != null && p.getCategory().getName() != null &&
                              p.getCategory().getName().toLowerCase().contains(q)))
                .map(this::mapProductWithSizes)
                .collect(Collectors.toList());
    }

    // ================= PRODUCT DETAIL =================
    @Override
    public List<ProductDTO> getRelatedProducts(Integer productId, int limit) {
        Product current = productRepository.findById(productId)
                .orElseThrow(() -> new RuntimeException("Product not found"));

        List<Product> related = productRepository.findAll().stream()
                .filter(p -> !p.getProductID().equals(productId) &&
                             p.getCategory() != null &&
                             current.getCategory() != null &&
                             p.getCategory().getCategoryID().equals(current.getCategory().getCategoryID()))
                .limit(limit)
                .collect(Collectors.toList());

        if (related.size() < limit) {
            int remain = limit - related.size();
            List<Product> additional = productRepository.findAll().stream()
                    .filter(p -> !p.getProductID().equals(productId) &&
                                 related.stream().noneMatch(r -> r.getProductID().equals(p.getProductID())))
                    .limit(remain)
                    .collect(Collectors.toList());
            related.addAll(additional);
        }

        return related.stream().map(this::mapProductWithSizes).collect(Collectors.toList());
    }

    // ================= PAGINATION / SORT =================
    @Override
    public Page<ProductDTO> getProductsPage(int page, int size) {
        Page<Product> productPage = productRepository.findAll(PageRequest.of(page, size));
        List<ProductDTO> dtos = productPage.getContent().stream()
                .map(this::mapProductWithSizes)
                .collect(Collectors.toList());
        return new PageImpl<>(dtos, PageRequest.of(page, size), productPage.getTotalElements());
    }

    @Override
    public List<ProductDTO> getProductsByCategorySorted(Integer categoryId, Sort sort) {
        return productRepository.findAll(sort).stream()
                .filter(p -> p.getCategory() != null &&
                             p.getCategory().getCategoryID().equals(categoryId))
                .map(this::mapProductWithSizes)
                .collect(Collectors.toList());
    }

    @Override
    public List<ProductDTO> getAllProductsSorted(Sort sort) {
        return productRepository.findAll(sort).stream()
                .map(this::mapProductWithSizes)
                .collect(Collectors.toList());
    }

    @Override
    public List<ProductDTO> getProductsByCategorySorted(Integer categoryId, String sortOrder) {
        Sort sort = Sort.by("price");
        if ("desc".equalsIgnoreCase(sortOrder)) sort = sort.descending();
        else sort = sort.ascending();
        return getProductsByCategorySorted(categoryId, sort);
    }

    @Override
    public Page<ProductDTO> getAllProducts(int page, int size, String sortBy, String sortDir) {
        Sort sort = Sort.by(sortBy);
        sort = "desc".equalsIgnoreCase(sortDir) ? sort.descending() : sort.ascending();
        Page<Product> productPage = productRepository.findAll(PageRequest.of(page, size, sort));
        List<ProductDTO> dtos = productPage.getContent().stream()
                .map(this::mapProductWithSizes)
                .collect(Collectors.toList());
        return new PageImpl<>(dtos, PageRequest.of(page, size, sort), productPage.getTotalElements());
    }

    // ================= EXTRA =================
    @Override
    public ProductDTO getBestSellingProduct() {
        return getBestSellers(1).isEmpty() ? null : getBestSellers(1).get(0);
    }

    @Override
    public Product getProductById(int id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Product not found"));
    }

    @Override
    public List<ProductImageDTO> getProductImagesByProductId(Integer productID) {
        return Collections.emptyList(); // có thể implement khi có ProductImageRepository
    }

    @Override
    public List<Product> findAll() {
        return productRepository.findAll();
    }

    @Override
    public List<Product> findByCategory(Integer categoryID) {
        return productRepository.findAll().stream()
                .filter(p -> p.getCategory() != null &&
                             p.getCategory().getCategoryID().equals(categoryID))
                .collect(Collectors.toList());
    }
}
