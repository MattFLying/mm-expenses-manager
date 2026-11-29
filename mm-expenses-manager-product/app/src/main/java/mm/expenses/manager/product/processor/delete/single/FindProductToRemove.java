package mm.expenses.manager.product.processor.delete.single;

import lombok.extern.slf4j.Slf4j;
import mm.expenses.manager.common.exceptions.api.ApiConflictException;
import mm.expenses.manager.common.exceptions.api.ApiException;
import mm.expenses.manager.common.exceptions.api.ApiNotFoundException;
import mm.expenses.manager.product.exception.ProductExceptionMessage;
import mm.expenses.manager.product.core.Product;
import mm.expenses.manager.product.core.ProductAsyncHandler;
import mm.expenses.manager.product.core.ProductRepository;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Step in chain of single {@link Product} deletion.
 * Finds requested product to be removed.
 */
@Slf4j
final class FindProductToRemove extends DeleteProductByIdChain {

    final static String PRODUCT_KEY = "product";

    private final ProductAsyncHandler asyncHandler;
    private final Instant deletionTime;

    FindProductToRemove(final ProductRepository repository, final ProductAsyncHandler asyncHandler, final Instant deletionTime) {
        super(repository);

        this.asyncHandler = asyncHandler;
        this.deletionTime = deletionTime;
    }

    @Override
    public Product handleRequest(final UUID productId) {
        try {
            final var existingProduct = findProductById(productId, false);
            if (Objects.isNull(existingProduct)) {
                throw new ApiNotFoundException(ProductExceptionMessage.PRODUCT_NOT_FOUND.withParameters(productId));
            }

            context.addArgument(PRODUCT_KEY, existingProduct);

            if (!hasNext()) {
                setNextHandler(new DeleteSingleProduct(repository, asyncHandler, deletionTime));
            }
            return next.handleRequest(productId);
        } catch (final ApiException exception) {
            throw exception;
        } catch (final Exception exception) {
            log.error("Unknown single product deletion error occurred.", exception);
            throw new ApiConflictException(ProductExceptionMessage.PRODUCT_CANNOT_BE_DELETED, exception);
        }
    }

}
