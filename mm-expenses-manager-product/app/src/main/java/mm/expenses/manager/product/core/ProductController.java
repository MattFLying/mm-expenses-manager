package mm.expenses.manager.product.core;

import lombok.RequiredArgsConstructor;
import mm.expenses.manager.common.postgresql.pagination.PaginationHelper;
import mm.expenses.manager.common.utils.config.PaginationConfig;
import mm.expenses.manager.common.exceptions.api.ApiConflictException;
import mm.expenses.manager.common.web.security.CurrentUserProvider;
import mm.expenses.manager.product.api.product.ProductApi;
import mm.expenses.manager.product.api.product.model.*;
import mm.expenses.manager.product.currency.PriceConverter;
import mm.expenses.manager.product.exception.ProductExceptionMessage;
import mm.expenses.manager.product.processor.search.ProductFilter;
import org.apache.commons.collections4.MapUtils;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Objects;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping(value = ProductController.PUBLIC_API_URL)
class ProductController implements ProductApi {

    static final String PUBLIC_API_URL = "/api/v1";

    private final PaginationHelper pagination;
    private final ProductService service;
    private final PriceConverter priceConverter;
    private final CurrentUserProvider currentUserProvider;

    @Override
    @PreAuthorize("hasAnyAuthority('getOwnProductsInfo', 'getProductsInfo')")
    @GetMapping(value = "/products", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ProductPage> findAll(@RequestParam(value = PaginationConfig.PAGE_NUMBER, required = false) final Integer pageNumber,
                                               @RequestParam(value = PaginationConfig.PAGE_SIZE, required = false) final Integer pageSize,
                                               @RequestParam(value = PaginationConfig.SORT, required = false) final SortProductRequest sortOrder,

                                               @RequestParam(value = ProductFilter.IS_DELETED_PROPERTY, required = false) final Boolean isDeleted,
                                               @RequestParam(value = ProductFilter.SHOULD_CONVERT_CURRENCY_PROPERTY, required = false) final Boolean shouldConvertCurrency,
                                               @RequestParam(value = ProductFilter.SHOULD_SEARCH_ALL_PRODUCTS_PROPERTY, required = false) final Boolean shouldSearchAllProducts,

                                               @RequestParam(value = ProductFilter.NAME_PROPERTY, required = false) final String name,
                                               @RequestParam(value = ProductFilter.NAME_OPERATION_PROPERTY, required = false) final TextOperationRequest nameOperation,

                                               @RequestParam(value = ProductFilter.PRICE_VALUE_PROPERTY, required = false) final BigDecimal priceValue,
                                               @RequestParam(value = ProductFilter.PRICE_VALUE_OPERATION_PROPERTY, required = false) final NumberOperationRequest priceValueOperation,

                                               @RequestParam(value = ProductFilter.PRICE_CURRENCY_PROPERTY, required = false) final String priceCurrency,
                                               @RequestParam(value = ProductFilter.PRICE_CURRENCY_OPERATION_PROPERTY, required = false) final CurrencyOperationRequest priceCurrencyOperation,

                                               @RequestParam(value = ProductFilter.GENERAL_QUERY_PROPERTY, required = false) final String query) {

        final var securityContext = currentUserProvider.getSecurityContext();
        final var queryFilter = ProductFilter.builder()
                .sortConfig(ProductSortOrder.of(sortOrder))
                .name(name)
                .nameOperation(nameOperation)
                .priceValue(priceValue)
                .priceValueOperation(priceValueOperation)
                .priceCurrency(priceCurrency)
                .priceCurrencyOperation(priceCurrencyOperation)
                .query(query)
                .isDeleted(isDeleted)
                .shouldConvertCurrency(shouldConvertCurrency)
                .shouldSearchAllProducts(shouldSearchAllProducts)
                .paginationConfig(pagination.getPageRequest(pageNumber, pageSize))
                .securityContext(securityContext)
                .build();

        return ResponseEntity.ok(service.search(securityContext, queryFilter, priceConverter.getDefaultCurrency()));
    }

    @Override
    @PreAuthorize("hasAnyAuthority('getOwnProductInfo', 'getProductInfo')")
    @GetMapping(value = "/products/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ProductResponse> findById(@PathVariable("id") final UUID id, final Boolean isDeleted) {
        return ResponseEntity.ok(service.findById(currentUserProvider.getSecurityContext(), id, isDeleted, priceConverter.getDefaultCurrency()));
    }

    @Override
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyAuthority('createOwnProduct', 'createProduct')")
    @PostMapping(value = "/products", produces = MediaType.APPLICATION_JSON_VALUE, consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ProductResponse> create(@RequestBody final CreateProductRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(currentUserProvider.getSecurityContext(), request, priceConverter.getDefaultCurrency()));
    }

    @Override
    @ResponseStatus(HttpStatus.OK)
    @PreAuthorize("hasAnyAuthority('updateOwnProduct', 'updateProduct')")
    @PatchMapping(value = "/products/{id}", produces = MediaType.APPLICATION_JSON_VALUE, consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ProductResponse> update(@PathVariable("id") final UUID id, @RequestBody final UpdateProductRequest request) {
        if (!isAnyUpdateProduct(request)) {
            throw new ApiConflictException(ProductExceptionMessage.PRODUCT_NO_UPDATE_DATA);
        }
        return ResponseEntity.ok(service.update(currentUserProvider.getSecurityContext(), id, request, priceConverter.getDefaultCurrency()));
    }

    @Override
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyAuthority('deleteOwnProduct', 'deleteProduct')")
    @DeleteMapping(value = "/products/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> deleteById(@PathVariable("id") final UUID id) {
        service.delete(currentUserProvider.getSecurityContext(), id);
        return ResponseEntity.noContent().build();
    }

    @Override
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyAuthority('deleteOwnProduct', 'deleteProduct')")
    @DeleteMapping(value = "/products/remove", produces = MediaType.APPLICATION_JSON_VALUE, consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> deleteByIds(@RequestBody final ProductIds request) {
        service.delete(currentUserProvider.getSecurityContext(), new HashSet<>(request.getIds()));

        return ResponseEntity.noContent().build();
    }

    private boolean isAnyUpdateProduct(final UpdateProductRequest request) {
        final var isNameUpdated = Objects.nonNull(request.getName());
        final var isPriceUpdated = Objects.nonNull(request.getPrice()) && isAnyUpdatePrice(request.getPrice());
        final var isDetailsUpdated = MapUtils.isNotEmpty(request.getDetails());

        return isNameUpdated || isPriceUpdated || isDetailsUpdated;
    }

    private boolean isAnyUpdatePrice(final UpdatePriceRequest request) {
        final var isCurrencyUpdated = Objects.nonNull(request.getCurrency());
        final var isValueUpdated = Objects.nonNull(request.getValue());

        return isCurrencyUpdated || isValueUpdated;
    }

}
