package mm.expenses.manager.product.processor.delete.single;

import lombok.extern.slf4j.Slf4j;
import mm.expenses.manager.common.exceptions.api.ApiConflictException;
import mm.expenses.manager.common.exceptions.api.ApiException;
import mm.expenses.manager.common.exceptions.api.ApiInternalErrorException;
import mm.expenses.manager.product.exception.ProductExceptionMessage;
import mm.expenses.manager.product.core.Product;
import mm.expenses.manager.product.core.ProductAsyncHandler;
import mm.expenses.manager.product.core.ProductRepository;
import org.springframework.dao.OptimisticLockingFailureException;

import java.util.UUID;

/**
 * Step in chain of single {@link Product} deletion.
 * Saves deleted product.
 */
@Slf4j
final class SaveDeletedProduct extends DeleteProductByIdChain {

    private final ProductAsyncHandler asyncHandler;

    SaveDeletedProduct(final ProductRepository repository, final ProductAsyncHandler asyncHandler) {
        super(repository);

        this.asyncHandler = asyncHandler;
    }

    @Override
    public Product handleRequest(final UUID productId) {
        try {
            context.getArgument(FindProductToRemove.PRODUCT_KEY)
                    .ifPresentOrElse(
                            product -> {
                                final var saved = repository.save((Product) product);
                                context.addArgument(Context.SAVED_KEY, saved);
                                context.addArgument(FindProductToRemove.PRODUCT_KEY, saved);
                            },
                            () -> {
                                log.error("Cannot delete single product because of one of required parameters is null.");
                                throw new ApiConflictException(ProductExceptionMessage.PRODUCT_CANNOT_BE_DELETED);
                            }
                    );

            if (!hasNext()) {
                setNextHandler(new AsyncProductDelete(repository, asyncHandler));
            }
            return next.handleRequest(productId);
        } catch (final IllegalArgumentException exception) {
            log.error("Product entity is null.", exception);
            throw new ApiConflictException(ProductExceptionMessage.PRODUCT_CANNOT_BE_DELETED, exception);
        } catch (final OptimisticLockingFailureException exception) {
            log.error("Product entity has optimistic lock failure.", exception);
            throw new ApiInternalErrorException(ProductExceptionMessage.PRODUCT_CANNOT_BE_DELETED, exception);
        } catch (final ApiException exception) {
            throw new ApiConflictException(ProductExceptionMessage.PRODUCT_CANNOT_BE_DELETED, exception);
        } catch (final Exception exception) {
            log.error("Unknown single product deletion error occurred.", exception);
            throw new ApiConflictException(ProductExceptionMessage.PRODUCT_CANNOT_BE_DELETED, exception);
        }
    }

}
