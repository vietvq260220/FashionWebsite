package com.java6.datn.Service;

import java.util.List;

import com.java6.datn.Entity.Product;
import com.java6.datn.Repository.ProductRepository;
import org.springframework.data.domain.Page;

import com.java6.datn.DTO.ProductDTO;
import org.springframework.data.domain.Sort;

public interface ProductService {

    java.util.List<com.java6.datn.DTO.ProductImageDTO> getProductImagesByProductId(Integer productID);

    List<ProductDTO> getAllProducts();
    

    ProductDTO getProductById(Integer id);
    

    ProductDTO createProduct(ProductDTO productDTO);
    

    ProductDTO updateProduct(Integer id, ProductDTO productDTO);
    

    void deleteProduct(Integer id);

    List<ProductDTO> getBestSellers(int limit);
    

    List<ProductDTO> getNewArrivals(int limit);
    

    List<ProductDTO> getHotSales(int limit);
    

    ProductDTO getFeaturedProduct();
    

    List<ProductDTO> searchProducts(String query);


    List<ProductDTO> getRelatedProducts(Integer productId, int limit);


    default List<ProductDTO> getRelatedProducts(Integer productId) {
        return getRelatedProducts(productId, 4);
    }


    Page<ProductDTO> getProductsPage(int page, int size);

    List<Product> findAll();
    List<Product> findByCategory(Integer categoryID);

    List<ProductDTO> getProductsByCategorySorted(Integer categoryId, Sort sort);

    List<ProductDTO> getAllProductsSorted(Sort sort);

    List<ProductDTO> getProductsByCategorySorted(Integer categoryId, String sortOrder);

    Page<ProductDTO> getAllProducts(int page, int size, String sortBy, String sortDir);

    ProductDTO getBestSellingProduct();

    Product getProductById(int id);

}
