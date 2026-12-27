package com.e_commerce.eCommerce.service;

import com.e_commerce.eCommerce.config.R2Properties;
import com.e_commerce.eCommerce.config.TenantContext;
import com.e_commerce.eCommerce.dto.*;
import com.e_commerce.eCommerce.entity.*;
import com.e_commerce.eCommerce.exception.*;
import com.e_commerce.eCommerce.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ProductService {
    private final VendorRepository vendorRepos;
    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final CategorySpecificationRepository categorySpecificationRepository;
    private final ProductSpecificationValueRepository productSpecificationValueRepository;
    private final CartsService cartsService;
    private final VendorRepository vendorRepository;
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final UserRepos userRepos;
    private final FlashSaleReporsitory flashSaleReporsitory;
    private final FlashSaleItemRepository flashSaleItemRepository;
    private final ProductReviewRepository productReviewRepository;
    private final BrandService brandService;
    private final BrandRepository brandRepository;
    private final InvoiceRepository invoiceRepository;

    private final R2Properties r2Properties;

    @Transactional
    @Caching(evict = {@CacheEvict(value = "adminProduct", key = "T(com.e_commerce.eCommerce.config.TenantContext).getTenantId()"), @CacheEvict(value = "products", key = "T(com.e_commerce.eCommerce.config.TenantContext).getTenantId()")})
    public String addProduct(ProductRequestDTO dto, CustomUserDetail userDetail) {
        String message="";
        User user = userDetail.getUser();
        String tenantId = TenantContext.getTenantId();
        if (!tenantId.equals(user.getTenantId())) {
            throw new TenantNoFoundException("Invalid Tenant");
        }
        ProductCategory category = categoryRepository.findByIdAndVendorId(dto.getCategoryId(), user.getVendorId()).orElseThrow(() ->
                new CategoryNotFoundException("Category does not exist."));
        Vendor vendor = vendorRepos.findById(user.getVendorId()).orElseThrow(() -> new vendorNotFoundException("Vendor Not Found"));
        LocalDateTime now = LocalDateTime.now();
        Product product = new Product();
        product.setTenantId(tenantId);
        product.setVendorId(vendor.getId());
        if (dto.getBrandId() != null) {
            if (!IsValidbrandForTenant(tenantId, dto.getBrandId())) {
                throw new BrandDoesNotExist("Invalid brand for this tenant.");
            }
            product.setBrandId(dto.getBrandId());
        }
        product.setCategoryId(category.getId());
        product.setProductName(dto.getProductName());
        product.setDescription(dto.getDescription());
        product.setSellingPrice(dto.getSellingPrice());
        product.setMrp(dto.getMrp());
        product.setStockQuantity(dto.getStockQuantity());
        product.setUnit(dto.getUnit());
        product.setProductImage(dto.getProductImage());
        product.setStatus(dto.getStatus());
        product.setCreatedAt(now);
        product.setUpdatedAt(now);
        product.setCreatedBy(userDetail.getId());
        product.setUpdatedBy(userDetail.getId());
        product.setFeatured(Boolean.TRUE.equals(dto.getFeatured()));
        Product savedProduct = productRepository.save(product);
        List<ProductSpecificationRequestDto> specifications = dto.getSpecifications();
        if (specifications != null && !specifications.isEmpty()) {
            Set<Long> specificationIds = new HashSet<>();
            List<ProductSpecificationValue> specificationValues = new ArrayList<>();
            for (ProductSpecificationRequestDto specificationDto : specifications) {
                if (!specificationIds.add(specificationDto.getCategorySpecificationId())) {
                    throw new InvalidStateException("Duplicate specification found.");
                }
                CategorySpecification specification = categorySpecificationRepository.findByIdAndCategoryIdAndTenantId(specificationDto.getCategorySpecificationId(), category.getId(), tenantId);
                if (specification == null) {
                    throw new RuntimeException("Invalid Value");
                }
                ProductSpecificationValue value = new ProductSpecificationValue();
                value.setTenantId(tenantId);
                value.setVendorId(user.getVendorId());
                value.setProduct(savedProduct);
                value.setCategorySpecification(specification);
                value.setValue(specificationDto.getValue());
                value.setCreatedAt(now);
                value.setUpdatedAt(now);
                value.setCreatedBy(userDetail.getId());
                value.setUpdatedBy(userDetail.getId());
                specificationValues.add(value);
            }

            productSpecificationValueRepository.saveAll(specificationValues);
        }

        return "Product Added Successfully "+message;
    }

    @Cacheable(value = "adminProduct", key = "T(com.e_commerce.eCommerce.config.TenantContext).getTenantId()")
    @Transactional(readOnly = true)
    public List<ProductResponseDTO> loadAllProductsAdmin(CustomUserDetail userDetail) {
        User user = userDetail.getUser();
        String tenantId = TenantContext.getTenantId();
        if (!tenantId.equalsIgnoreCase(user.getTenantId())) {
            throw new TenantNoFoundException("Invalid Tenant");
        }
        List<ProductResponseDTO> products = productRepository.loadAllProducts(tenantId, user.getVendorId());

        for (ProductResponseDTO dto : products) {

            List<ProductSpecificationValue> values = productSpecificationValueRepository.findByProductIdAndTenantId(dto.getId(), tenantId);

            List<ProductSpecificationResponeDto> specs = values.stream().map(value -> {
                ProductSpecificationResponeDto spec = new ProductSpecificationResponeDto();

                spec.setCategorySpecificationId(value.getCategorySpecification().getId());

                spec.setSpecificationName(value.getCategorySpecification().getSpecificationName());

                spec.setValue(value.getValue());

                return spec;
            }).toList();

            dto.setSpecifications(specs);
        }

        return products;
    }

    @Caching(evict = {@CacheEvict(value = "adminProduct", key = "T(com.e_commerce.eCommerce.config.TenantContext).getTenantId()"), @CacheEvict(value = "productsById", key = "T(com.e_commerce.eCommerce.config.TenantContext).getTenantId() + ':' + #id"), @CacheEvict(value = "productsByIds", key = "T(com.e_commerce.eCommerce.config.TenantContext).getTenantId() + ':' + #id"), @CacheEvict(value = "products", key = "T(com.e_commerce.eCommerce.config.TenantContext).getTenantId()")})
    @Transactional
    public String updateProduct(Long id, ProductRequestDTO dto, CustomUserDetail userDetail) {
        String tenantId = TenantContext.getTenantId();
        User user = userDetail.getUser();
        if (!tenantId.equalsIgnoreCase(user.getTenantId())) {
            throw new vendorNotFoundException("Vendor does not exist.");
        }
        Product product = productRepository.findByIdAndTenantIdAndVendorId(id, tenantId, user.getVendorId());
        if (product == null) {
            throw new ProductNotFoundException("Product does not exist.");
        }
        ProductCategory category = categoryRepository.findByIdAndVendorId(dto.getCategoryId(), user.getVendorId()).orElseThrow(() -> new CategoryNotFoundException("Category does not exist."));
        if (category.getId() != dto.getCategoryId()) {
            throw new InvalidStateException("Category cannot be Changed ...");
        }
        if (dto.getMrp() != null && dto.getSellingPrice().compareTo(dto.getMrp()) > 0) {
            throw new InvaidPriceException("Selling Price cannot be greater than MRP.");
        }
        if(dto.getBrandId()!=null){
            boolean isActiveBrand=brandService.isActivebrand(dto.getBrandId(), tenantId);
            if(!isActiveBrand){
                throw new BrandDoesNotExist("Brand does Not Exist");
            }
        }
        product.setBrandId(dto.getBrandId());
        product.setCategoryId(category.getId());
        product.setProductName(dto.getProductName());
        product.setDescription(dto.getDescription());
        product.setSellingPrice(dto.getSellingPrice());
        product.setMrp(dto.getMrp());
        product.setStockQuantity(dto.getStockQuantity());
        product.setUnit(dto.getUnit());
        product.setStatus(dto.getStatus());
        product.setFeatured(Boolean.TRUE.equals(dto.getFeatured()));
        if (dto.getProductImage() != null && !dto.getProductImage().isBlank()) {
            product.setProductImage(dto.getProductImage());
        }
        LocalDateTime now = LocalDateTime.now();
        product.setUpdatedAt(now);
        product.setUpdatedBy(userDetail.getId());


        List<CategorySpecification> categorySpecifications = categorySpecificationRepository.findByCategoryIdAndTenantId(category.getId(), tenantId);

        Map<Long, CategorySpecification> specificationMap = categorySpecifications.stream().collect(Collectors.toMap(CategorySpecification::getId, Function.identity()));

        for (ProductSpecificationRequestDto specificationDto : dto.getSpecifications()) {

            CategorySpecification categorySpecification = specificationMap.get(specificationDto.getCategorySpecificationId());

            if (categorySpecification == null) {
                throw new RuntimeException("Invalid Specification Id : " + specificationDto.getCategorySpecificationId());
            }

            ProductSpecificationValue productSpecificationValue = productSpecificationValueRepository.findByProductIdAndCategorySpecificationIdAndTenantId(product.getId(), specificationDto.getCategorySpecificationId(), tenantId);

            if (productSpecificationValue == null) {

                productSpecificationValue = new ProductSpecificationValue();

                productSpecificationValue.setTenantId(tenantId);
                productSpecificationValue.setVendorId(user.getVendorId());
                productSpecificationValue.setProduct(product);
                productSpecificationValue.setCategorySpecification(categorySpecification);
                productSpecificationValue.setCreatedAt(now);
                productSpecificationValue.setCreatedBy(userDetail.getId());
            }

            productSpecificationValue.setValue(specificationDto.getValue());
            productSpecificationValue.setUpdatedAt(now);
            productSpecificationValue.setUpdatedBy(userDetail.getId());

            productSpecificationValueRepository.save(productSpecificationValue);
        }

        productRepository.save(product);

        return "Product Updated Successfully.";
    }

    @Caching(evict = {@CacheEvict(value = "adminProduct", key = "T(com.e_commerce.eCommerce.config.TenantContext).getTenantId()"), @CacheEvict(value = "productsById", key = "T(com.e_commerce.eCommerce.config.TenantContext).getTenantId() + ':' + #id"), @CacheEvict(value = "productsByIds", key = "T(com.e_commerce.eCommerce.config.TenantContext).getTenantId() + ':' + #id"), @CacheEvict(value = "products", key = "T(com.e_commerce.eCommerce.config.TenantContext).getTenantId()")})
    public String deleteProduct(CustomUserDetail userDetail, Long id) {
        String tenantId = TenantContext.getTenantId();
        User user = userDetail.getUser();

        if (!tenantId.equalsIgnoreCase(user.getTenantId())) {
            throw new vendorNotFoundException("Vendor does not exist.");
        }

        Product product = productRepository.findByIdAndTenantIdAndVendorId(id, tenantId, user.getVendorId());

        if (product == null) {
            throw new ProductNotFoundException("Product does not exist.");
        }
        productRepository.delete(product);
        return "Product Deleted Successfully";
    }

    @Cacheable(value = "productsById", key = "T(com.e_commerce.eCommerce.config.TenantContext).getTenantId() + ':' + #ids")

    public ProductResponseDTO getProductById(Long ids) {

        String tenantId = TenantContext.getTenantId();
         Map<Long,String> brandDetails=brandService.getBrandNameAndId(tenantId);
        Product product = productRepository.findByIdAndTenantIdAndStatus(ids, tenantId, ProductStatus.ACTIVE);

        if (product == null) {
            throw new ProductNotFoundException("Product not found.");
        }

        ProductCategory productCategory = categoryRepository.findByIdAndTenantIdAndStatus(product.getCategoryId(), tenantId, CategoryStatus.ACTIVE

        );

        List<ProductSpecificationValue> productSpecificationValues = productSpecificationValueRepository.findByProductIdAndTenantId(ids, tenantId);

        List<ProductSpecificationResponeDto> specificationDtos = productSpecificationValues.stream().map(value -> ProductSpecificationResponeDto.builder().categorySpecificationId(value.getCategorySpecification().getId()).value(value.getValue()).build()).toList();
        return ProductResponseDTO.builder()
                .id(product.getId())
                .categoryId(product.getCategoryId())
                .brandId(product.getBrandId())
                .brandName(brandDetails.get(product.getBrandId()))
                .categoryName(productCategory != null ? productCategory.getCategoryName() : null)
                .productName(product.getProductName())
                .sellingPrice(product.getSellingPrice())
                .mrp(product.getMrp())
                .stockQuantity(product.getStockQuantity())
                .unit(product.getUnit())
                .productImage(product.getProductImage())
                .status(ProductStatus.ACTIVE)
                .description(product.getDescription())
                .createdAt(product.getCreatedAt())
                .updatedAt(product.getUpdatedAt())
                .specifications(specificationDtos)
                .build();
       }

    @Cacheable(value = "productsByIds", key = "T(com.e_commerce.eCommerce.config.TenantContext).getTenantId() + ':' + #productId")
    public ProductResponseDTOs findByProductId(Long productId) {

        String tenantId = TenantContext.getTenantId();

        if (tenantId == null || tenantId.isBlank()) {
            throw new TenantNoFoundException("Invalid Tenant");
        }
        Vendor vendor = vendorRepository.findByTenantId(tenantId).orElseThrow(() -> new vendorNotFoundException("Vendor Does Not Exist"));
        Product product = productRepository.findByIdAndTenantIdAndStatus(productId, tenantId, ProductStatus.ACTIVE);

        if (product == null) {
            throw new ProductNotFoundException("Product Does Not Exist");
        }
        Long categoryId = product.getCategoryId();

        if (categoryId == null) {
            throw new CategoryNotFoundException("Category is not assigned to this product");
        }
        ProductCategory category = categoryRepository.findByIdAndVendorIdAndTenantId(categoryId, vendor.getId(), tenantId);

        if (category == null) {
            throw new CategoryNotFoundException("Product Category Does Not Exist");
        }
        ProductResponseDTOs response = new ProductResponseDTOs();

        response.setProductId(product.getId());
        response.setName(product.getProductName());

        response.setBrand(vendor.getStoreName());
        response.setVendorId(vendor.getId());
        response.setBusinessName(vendor.getBussinessName());

        String image = product.getProductImage();

        if (image != null && !image.isBlank()) {
            response.setImage(
                    image.startsWith("http://") || image.startsWith("https://")
                            ? image
                            : r2Properties.getPublicUrl() + "/" + image
            );
        }
        response.setImages(null);
        response.setRating(4.4);
        response.setReviewCount(50);

        response.setPrice(product.getSellingPrice());
        response.setOldPrice(product.getMrp());
        if (product.getSellingPrice() != null && product.getMrp() != null && product.getMrp().compareTo(BigDecimal.ZERO) > 0) {

            response.setDiscountPercent(cartsService.findDiscount(product.getSellingPrice(), product.getMrp()));

        } else {
            response.setDiscountPercent(BigDecimal.ZERO);
        }
        if (product.getStockQuantity() == null || product.getStockQuantity() <= 0) {

            response.setStockLevel("out_of_stock");

        } else if (product.getStockQuantity() <= 10) {

            response.setStockLevel("low_stock");

        } else {

            response.setStockLevel("in_stock");
        }

        response.setDeliveryEta("Delivery Within 0-1 Days");
        response.setDescription(product.getDescription());

        List<CategorySpecification> categorySpecifications = categorySpecificationRepository.findByCategoryIdAndVendorIdAndTenantIdAndStatusOrderByDisplayOrderAsc(category.getId(), vendor.getId(), tenantId, CategoryStatus.ACTIVE);

        List<ProductSpecificationResponeDto> specificationResponse = new ArrayList<>();

        if (categorySpecifications != null && !categorySpecifications.isEmpty()) {

            for (CategorySpecification specification : categorySpecifications) {

                if (specification == null || specification.getId() == null) {
                    continue;
                }


                ProductSpecificationValue value = productSpecificationValueRepository.findByProductIdAndCategorySpecificationIdAndTenantId(product.getId(), specification.getId(), tenantId);

                if (value == null) {
                    continue;
                }

                ProductSpecificationResponeDto specificationDto = new ProductSpecificationResponeDto();

                specificationDto.setCategorySpecificationId(specification.getId());

                specificationDto.setSpecificationName(specification.getSpecificationName());

                specificationDto.setValue(value.getValue());

                specificationResponse.add(specificationDto);
            }
        }
        response.setProductSpecificationResponeDtos(specificationResponse);

        return response;
    }

    public List<RelatedProductDTO> getReleatedproducts(Long productId) {
        String tenantId = TenantContext.getTenantId();
        if (tenantId == null || tenantId.isBlank()) {
            throw new TenantNoFoundException("Invalid Tenant");
        }
        Vendor vendor = vendorRepository.findByTenantId(tenantId).orElseThrow(() -> new vendorNotFoundException("Vendor Does Not Exist"));
        Product product = productRepository.findByIdAndTenantIdAndStatus(productId, tenantId, ProductStatus.ACTIVE);
        Long categoryId = product.getCategoryId();
        List<Product> relatedProducts = productRepository.findTop4ByTenantIdAndVendorIdAndCategoryIdAndStatusAndIdNotOrderByTotalSoldDesc(tenantId, vendor.getId(), categoryId, ProductStatus.ACTIVE, product.getId());
        List<RelatedProductDTO> relatedProductDTOList = new ArrayList<>();
        for (Product product1 : relatedProducts) {
            RelatedProductDTO relatedProductDTO = new RelatedProductDTO();
            relatedProductDTO.setProductId(product1.getId());
            relatedProductDTO.setName(product1.getProductName());
            relatedProductDTO.setBrand(vendor.getStoreName());
            String image=product1.getProductImage();
            if (image != null && !image.isBlank()) {
                relatedProductDTO.setImage(
                        image.startsWith("http://") || image.startsWith("https://")
                                ? image
                                : r2Properties.getPublicUrl() + "/" + image
                );
            }
            relatedProductDTO.setPrice(product1.getSellingPrice());
            relatedProductDTO.setOldPrice(product1.getMrp());
            relatedProductDTO.setDiscountPercent(cartsService.findDiscount(product1.getSellingPrice(), product1.getMrp()));
            relatedProductDTO.setReviewCount(50);
            if (product1.getStockQuantity() >= 10) {
                relatedProductDTO.setStockLevel("in_stock");

            } else if (product1.getStockQuantity() == 0) {
                relatedProductDTO.setStockLevel("out_of_stock");

            } else {
                relatedProductDTO.setStockLevel("low_stock");
            }
            relatedProductDTOList.add(relatedProductDTO);


        }
        return relatedProductDTOList;


    }

    @Transactional(readOnly = true)
    public List<OrderResponseDto> getOrerdetail(CustomUserDetail customUserDetail) {
        String tenantId = TenantContext.getTenantId();
        if (customUserDetail == null) {
            throw new UsernameNotFoundException("Please login");
        }
        if (!customUserDetail.getUser().getRole().equals(Roles.ADMIN)) {
            throw new UnauthorizedException("Unauthorized To access");

        }
        HashMap<Long, HashMap<Long, String>> customerDetail = getAllCustomerWithOrder(tenantId);
        List<Order> orderList = orderRepository.findAllByTenantIdAndReturnStatusOrderByCreatedAtDesc(tenantId, ReturnStatus.NONE);
        Set<Long> orderids=new HashSet<>();
        for(Order order:orderList){
            orderids.add(order.getId());
        }
        HashMap<Long,Boolean> invoiceGeration=findOrderInvoiceStatus(tenantId,orderids);
        List<OrderResponseDto> orderResponseDto = new ArrayList<>();
        for (Order order : orderList) {
            String customerName = "";
            if (customerDetail != null) {
                HashMap<Long, String> userDetail = customerDetail.get(order.getUserId());
                if (userDetail != null) {
                    customerName = userDetail.getOrDefault(order.getUserId(), "N/A");
                }
            }

            OrderResponseDto orderResponseDto1 = new OrderResponseDto();
            List<OrderItemDTo> orderItemsDto = new ArrayList<>();
            orderResponseDto1.setOrderNo(order.getId());
            orderResponseDto1.setCustomer(customerName);
            orderResponseDto1.setOrderId(order.getOrderNumber());
            orderResponseDto1.setDate(String.valueOf(order.getCreatedAt()));
            orderResponseDto1.setStatus(String.valueOf(order.getOrderStatus()));
            orderResponseDto1.setTotal(order.getTotal());
            orderResponseDto1.setPaymentMethod(order.getPaymentMethod());
            orderResponseDto1.setPaymentStatus(order.getPaymentStatus());
            Boolean isGenerated = invoiceGeration != null
                    ? invoiceGeration.get(order.getId())
                    : null;

            if (Boolean.TRUE.equals(isGenerated)) {
                orderResponseDto1.setInvoiceGenerated(true);
            } else {
                orderResponseDto1.setInvoiceGenerated(false);
            }
            List<OrderItem> orderItems = orderItemRepository.findAllByOrderIdAndTenantId(order.getId(), tenantId);
            for (OrderItem orderItem : orderItems) {
                OrderItemDTo orderItemDTo = new OrderItemDTo();
                orderItemDTo.setProductId(orderItem.getProductId());
                orderItemDTo.setName(orderItem.getProductName());
                String image=orderItem.getImageUrl();
                if (image != null && !image.isBlank()) {
                    orderItemDTo.setImage(
                            image.startsWith("http://") || image.startsWith("https://")
                                    ? image
                                    : r2Properties.getPublicUrl() + "/" + image
                    );
                }
                orderItemDTo.setPrice(orderItem.getSellingPrice());
                if (order.getOrderStatus() == OrderStatus.DELIVERED && order.getReturnStatus() == ReturnStatus.NONE) {
                    orderItemDTo.setReview(true);

                } else {
                    orderItemDTo.setReview(false);
                }

                orderItemsDto.add(orderItemDTo);
            }
            orderResponseDto1.setOrderItemDToList(orderItemsDto);

            orderResponseDto.add(orderResponseDto1);

        }
        return orderResponseDto;

    }

    private HashMap<Long, Boolean> findOrderInvoiceStatus(String tenantId, Set<Long> orderids) {
        if(tenantId==null || tenantId.isBlank()){
            throw new TenantNoFoundException("Tenant Id is Null");
        }
        if(orderids==null || orderids.isEmpty()){
            return null;
        }
        HashMap<Long, Boolean> statusMap = new HashMap<>();

        List<Object[]> results = invoiceRepository.findInvoiceGenrationstatus(
                tenantId, orderids, InvoiceStatus.GENERATED
        );

        for (Object[] row : results) {
            statusMap.put(
                    (Long) row[0],
                    (Boolean) row[1]
            );
        }
        return statusMap;
    }

    private HashMap<Long, HashMap<Long, String>> getAllCustomerWithOrder(String tenantId) {
        Set<Long> ids = new HashSet<>();
        List<Order> orders = orderRepository.findAllByTenantId(tenantId);
        for (Order order : orders) {
            ids.add(order.getUserId());
        }
        List<User> users = userRepos.findAllByIdIn(ids);
        HashMap<Long, HashMap<Long, String>> result = new HashMap<>();

        for (User user : users) {

            HashMap<Long, String> innerMap = new HashMap<>();
            innerMap.put(user.getId(), user.getFirstName() + " " + user.getLastName());

            result.put(user.getId(), innerMap);
        }
        return result;
    }

    @Transactional
    public FlashSaleRequestDto createFlashSale(CustomUserDetail userDetail, FlashSaleRequestDto request) {
        String tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new TenantNoFoundException("Invalid tenant.");
        }
        if (userDetail == null || userDetail.getRole() != Roles.ADMIN) {
            throw new UnauthorizedException("Unauthorized access.");
        }
        Vendor vendor = vendorRepository.findByTenantId(tenantId).orElseThrow(() -> new vendorNotFoundException("Vendor not found."));

        if (request.getEndDateTime().isBefore(request.getStartDateTime()) || request.getEndDateTime().isEqual(request.getStartDateTime())) {
            throw new InvalidStateException("End date must be after start date.");
        }

        if (request.getDiscountType() == DiscountType.PERCENTAGE && request.getDiscountValue().compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new InvalidStateException("Percentage cannot exceed 100.");
        }
        List<FlashSale> conflictingFlashSales = flashSaleReporsitory.findConflictingFlashSales(tenantId, vendor.getId(), request.getStartDateTime(), request.getEndDateTime(), FlashSaleStatus.ACTIVE);

        if (!conflictingFlashSales.isEmpty()) {
            throw new InvalidStateException("Another Flash Sale already exists for the selected duration. Please choose different start and end date.");
        }
        FlashSale flashSale = FlashSale.builder().tenantId(tenantId).vendorId(vendor.getId()).saleName(request.getSaleName()).description(request.getDescription()).discountType(request.getDiscountType()).discountValue(request.getDiscountValue()).maxDiscountCap(request.getMaxDiscountCap()).startDateTime(request.getStartDateTime()).endDateTime(request.getEndDateTime()).status(request.getStatus()).createdBy(userDetail.getId()).updatedBy(userDetail.getId()).build();

        List<FlashSaleItem> items = new ArrayList<>();

        for (FlashSaleItemDto dto : request.getItems()) {

            Product product = productRepository.findByIdAndTenantIdAndVendorId(dto.getProductId(), tenantId, vendor.getId());
            if (product == null) {
                throw new ProductNotFoundException("Product not Found : " + dto.getProductId());
            }

            BigDecimal originalPrice1 = product.getMrp();
            BigDecimal originalPrice = product.getSellingPrice();
            BigDecimal salePrice;

            if (request.getDiscountType() == DiscountType.PERCENTAGE) {

                BigDecimal discount = originalPrice.multiply(request.getDiscountValue()).divide(BigDecimal.valueOf(100));

                if (request.getMaxDiscountCap() != null && discount.compareTo(request.getMaxDiscountCap()) > 0) {
                    discount = request.getMaxDiscountCap();
                }

                salePrice = originalPrice.subtract(discount);

            } else {

                salePrice = originalPrice.subtract(request.getDiscountValue());

            }

            if (salePrice.compareTo(BigDecimal.ZERO) < 0) {
                salePrice = BigDecimal.ZERO;
            }

            FlashSaleItem item = FlashSaleItem.builder().flashSale(flashSale).productId(product.getId()).originalPrice(originalPrice1).salePrice(salePrice).build();

            items.add(item);
        }

        flashSale.setItems(items);

        flashSaleReporsitory.save(flashSale);

        return request;
    }

    @Transactional
    public List<FlashSaleResponseDto> getAllFlashSales(CustomUserDetail userDetail) {

        List<FlashSaleResponseDto> response = new ArrayList<>();

        String tenantId = TenantContext.getTenantId();

        if (tenantId == null) {
            throw new TenantNoFoundException("Invalid tenant.");
        }

        if (userDetail == null || userDetail.getRole() != Roles.ADMIN) {
            throw new UnauthorizedException("Unauthorized access.");
        }

        Vendor vendor = vendorRepository.findByTenantId(tenantId).orElseThrow(() -> new vendorNotFoundException("Vendor not found."));

        List<FlashSale> flashSales = flashSaleReporsitory.findAllByTenantIdAndVendorId(tenantId, vendor.getId());

        if (flashSales.isEmpty()) {
            return response;
        }

        for (FlashSale flashSale : flashSales) {

            FlashSaleResponseDto dto = new FlashSaleResponseDto();

            dto.setId(flashSale.getId());
            dto.setSaleName(flashSale.getSaleName());
            dto.setDescription(flashSale.getDescription());
            dto.setDiscountType(flashSale.getDiscountType());
            dto.setDiscountValue(flashSale.getDiscountValue());
            dto.setMaxDiscountCap(flashSale.getMaxDiscountCap());
            dto.setStartDateTime(flashSale.getStartDateTime());
            dto.setEndDateTime(flashSale.getEndDateTime());
            dto.setStatus(flashSale.getStatus());

            List<FlashSaleItemResponseDto> itemDtos = new ArrayList<>();

            for (FlashSaleItem flashSaleItem : flashSale.getItems()) {

                Product product = productRepository.findByIdAndTenantId(flashSaleItem.getProductId(), tenantId);

                if (product == null) {
                    continue;
                }

                BigDecimal originalPrice = product.getMrp();
                BigDecimal salePrice;


                FlashSaleItemResponseDto itemDto = new FlashSaleItemResponseDto();

                itemDto.setProductId(product.getId());
                itemDto.setProductName(product.getProductName());
                itemDto.setOriginalPrice(flashSaleItem.getOriginalPrice());
                itemDto.setSalePrice(flashSaleItem.getSalePrice());

                itemDtos.add(itemDto);
            }

            dto.setItems(itemDtos);

            response.add(dto);
        }

        return response;
    }


    @Transactional
    public String updateFlashSale(CustomUserDetail userDetail, Long flashSaleId, FlashSaleRequestDto request) {


        String tenantId = TenantContext.getTenantId();

        if (tenantId == null) {

            throw new TenantNoFoundException("Invalid tenant.");
        }

        if (userDetail == null || userDetail.getRole() != Roles.ADMIN) {
            throw new UnauthorizedException("Unauthorized access.");
        }

        Vendor vendor = vendorRepository.findByTenantId(tenantId).orElseThrow(() -> {
            return new vendorNotFoundException("Vendor not found.");
        });


        FlashSale flashSale = flashSaleReporsitory.findByTenantIdAndVendorIdAndId(tenantId, vendor.getId(), flashSaleId);

        if (flashSale == null) {

            throw new RuntimeException("Flash Sale does not exist.");
        }

        if (!request.getEndDateTime().isAfter(request.getStartDateTime())) {
            throw new InvalidStateException("End date must be after start date.");
        }

        if (request.getDiscountType() == DiscountType.PERCENTAGE && request.getDiscountValue().compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new InvalidStateException("Percentage discount cannot exceed 100.");
        }
        List<FlashSale> conflictingFlashSales = flashSaleReporsitory.findConflictingFlashSalesForUpdate(tenantId, vendor.getId(), request.getStartDateTime(), request.getEndDateTime(), FlashSaleStatus.ACTIVE, flashSaleId);

        if (!conflictingFlashSales.isEmpty()) {
            throw new InvalidStateException("Another Flash Sale already exists for the selected duration. Please choose different start and end date.");
        }
        flashSale.setSaleName(request.getSaleName());
        flashSale.setDescription(request.getDescription());
        flashSale.setDiscountType(request.getDiscountType());
        flashSale.setDiscountValue(request.getDiscountValue());
        flashSale.setMaxDiscountCap(request.getMaxDiscountCap());
        flashSale.setStartDateTime(request.getStartDateTime());
        flashSale.setEndDateTime(request.getEndDateTime());
        flashSale.setStatus(request.getStatus());
        flashSale.setUpdatedBy(userDetail.getId());
        flashSaleItemRepository.deleteAllByFlashSaleId(flashSale.getId());
        flashSaleItemRepository.flush();

        flashSale.getItems().clear();

        for (FlashSaleItemDto dto : request.getItems()) {

            Product product = productRepository.findByIdAndTenantIdAndVendorId(dto.getProductId(), tenantId, vendor.getId());

            if (product == null) {
                throw new ProductNotFoundException("Product not found : " + dto.getProductId());
            }

            BigDecimal originalPrice = product.getSellingPrice();
            BigDecimal originalPrice1 = product.getMrp();

            BigDecimal salePrice;

            if (request.getDiscountType() == DiscountType.PERCENTAGE) {

                BigDecimal discount = originalPrice.multiply(request.getDiscountValue()).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);

                if (request.getMaxDiscountCap() != null && discount.compareTo(request.getMaxDiscountCap()) > 0) {
                    discount = request.getMaxDiscountCap();
                }

                salePrice = originalPrice.subtract(discount);

            } else {

                salePrice = originalPrice.subtract(request.getDiscountValue());

            }

            if (salePrice.compareTo(BigDecimal.ZERO) < 0) {
                salePrice = BigDecimal.ZERO;
            }

            FlashSaleItem item = FlashSaleItem.builder().flashSale(flashSale).productId(product.getId()).originalPrice(originalPrice1).salePrice(salePrice).build();

            flashSale.getItems().add(item);
        }

        flashSaleReporsitory.saveAndFlush(flashSale);
        return "Flash Sale Updated Successfully";
    }

    public String deleteFlashSale(CustomUserDetail userDetail, Long flashSaleId) {
        String tenantId = TenantContext.getTenantId();
        if (tenantId == null) {

            throw new TenantNoFoundException("Invalid tenant.");
        }

        if (userDetail == null || userDetail.getRole() != Roles.ADMIN) {

            throw new UnauthorizedException("Unauthorized access.");
        }

        Vendor vendor = vendorRepository.findByTenantId(tenantId).orElseThrow(() -> {

            return new vendorNotFoundException("Vendor not found.");
        });

        FlashSale flashSale = flashSaleReporsitory.findByTenantIdAndVendorIdAndId(tenantId, vendor.getId(), flashSaleId);

        if (flashSale == null) {
            throw new RuntimeException("Flash Sale does not exist.");
        }
        flashSaleReporsitory.deleteById(flashSaleId);
        return flashSale.getSaleName() + " deleted Successfully";

    }

    public FlashSaleDashBoardResponseDTO getFlashSaleProduct() {

        String tenantId = TenantContext.getTenantId();
        FlashSaleDashBoardResponseDTO flashSaleDashBoardResponseDTO = new FlashSaleDashBoardResponseDTO();

        if (tenantId == null) {
            throw new TenantNoFoundException("Invalid tenant.");
        }
        Vendor vendor = vendorRepository.findByTenantId(tenantId).orElseThrow(() -> {

            return new vendorNotFoundException("Vendor not found.");
        });
        LocalDateTime now = LocalDateTime.now();

        FlashSale activeFlashSale = flashSaleReporsitory.findByTenantIdAndStatusAndStartDateTimeLessThanEqualAndEndDateTimeGreaterThanEqual(tenantId, FlashSaleStatus.ACTIVE, now, now);

        if (activeFlashSale == null || activeFlashSale.getStartDateTime().isAfter(now)) {

            throw new RuntimeException("No Active Flash Sale");
        }
        LocalDateTime start = activeFlashSale.getStartDateTime();
        LocalDateTime end = activeFlashSale.getEndDateTime();

        long startMillis = start.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();

        long endMillis = end.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        flashSaleDashBoardResponseDTO.setEndsAt(endMillis);
        flashSaleDashBoardResponseDTO.setStartedAt(startMillis);
        List<FlashSaleItem> flashSaleItems = activeFlashSale.getItems();
        List<ProductDTO> productDTOS = new ArrayList<>();
        for (FlashSaleItem flashSaleItem : flashSaleItems) {
            Product product = productRepository.findByIdAndTenantId(flashSaleItem.getProductId(), tenantId);
            ProductDTO productDTO = new ProductDTO();
            productDTO.setProductId(String.valueOf(flashSaleItem.getProductId()));
            productDTO.setName(product.getProductName());
            productDTO.setBrand(vendor.getStoreName());
            productDTO.setVendorId(String.valueOf(vendor.getId()));
            productDTO.setVendorName(vendor.getFirstName());
            productDTO.setBusinessName(vendor.getBussinessName());
            String image=product.getProductImage();
            if (image != null && !image.isBlank()) {
                productDTO.setImage(
                        image.startsWith("http://") || image.startsWith("https://")
                                ? image
                                : r2Properties.getPublicUrl() + "/" + image
                );
            }
            productDTO.setImages(Collections.singletonList(r2Properties.getPublicUrl() + "/" + product.getProductImage()));
            productDTO.setDescription(product.getDescription());
            productDTO.setRating(5.0);
            productDTO.setReviewCount(115);
            productDTO.setOldPrice(flashSaleItem.getOriginalPrice());
            productDTO.setPrice(flashSaleItem.getSalePrice());
            productDTO.setDiscountPercent(cartsService.findDiscount(flashSaleItem.getSalePrice(), flashSaleItem.getOriginalPrice()));
            productDTO.setStockLevel(String.valueOf(product.getStockQuantity()));
            productDTO.setDeliveryEta("Next day");

            productDTO.setProductSpecificationResponeDtos(null);
            productDTOS.add(productDTO);
        }
        flashSaleDashBoardResponseDTO.setProducts(productDTOS);
        return flashSaleDashBoardResponseDTO;


    }

    @Transactional
    public String addreviewToProduct(CustomUserDetail userDetail, ReviewRequetDTO reviewRequetDTO, String orderNum) {
        String tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new TenantNoFoundException("No tenant");
        }
        Optional<Vendor> vendor = vendorRepository.findByTenantId(tenantId);
        if (vendor.isEmpty()) {
            throw new vendorNotFoundException("Tenant does Not Exists");
        }
        if (userDetail == null) {
            throw new UnauthorizedException ("Please Login First");
        }
        String orderId = orderNum;
        Order order = orderRepository.findByTenantIdAndOrderNumber(tenantId, orderId);
        if (order == null) {
            throw new OrderNotFoundException("Order does Not exist");
        }
        if (order.getOrderStatus() != OrderStatus.DELIVERED) {
            throw new InvalidStateException("You cannot review before order delivery.");
        }

        if (order.getReturnStatus() != ReturnStatus.NONE) {
            throw new InvalidStateException("You cannot review this product because a return has been initiated.");
        }
        Long pid = Long.valueOf(reviewRequetDTO.getProductId());
        OrderItem existence = orderItemRepository.findByOrderIdAndProductIdAndTenantId(order.getId(), pid, tenantId);
        if (existence == null) {
            throw new InvalidStateException("You cnnot review this item..Purchase it to review");
        }
        if (existence.isReview()) {
            throw new InvalidStateException("Already reviewed");
        }
        existence.setReview(true);

        ProductReview productReview = ProductReview.builder().productId(pid).tenantId(tenantId).vendorId(vendor.get().getId()).orderItemId(existence.getId()).userId(userDetail.getId()).rating(reviewRequetDTO.getRating()).reviewTitle("Item Review").reviewText(reviewRequetDTO.getText()).status(ReviewStatus.PENDING).build();
        productReviewRepository.save(productReview);
        orderItemRepository.save(existence);
        return "Thanks For Your Review";
    }
    private boolean IsValidbrandForTenant(String tenantId,Long id){
        if(id==null){
            return false;
        }
        boolean isValid=brandRepository.existsByIdAndTenantId(id,tenantId);
        if(!isValid){
            return false;
        }
        return true;
    }
}
