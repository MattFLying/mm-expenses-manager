package mm.expenses.manager.product.processor.delete.many;

import lombok.extern.slf4j.Slf4j;
import mm.expenses.manager.common.exceptions.api.ApiConflictException;
import mm.expenses.manager.common.exceptions.api.ApiException;
import mm.expenses.manager.common.utils.processor.ProcessorHandler;
import mm.expenses.manager.common.web.chain.SecuredChainCommandExecution;
import mm.expenses.manager.product.core.Product;
import mm.expenses.manager.product.core.ProductAsyncHandler;
import mm.expenses.manager.product.core.ProductMapper;
import mm.expenses.manager.product.core.ProductRepository;
import mm.expenses.manager.product.currency.PriceConverter;
import mm.expenses.manager.product.exception.ProductExceptionMessage;
import mm.expenses.manager.product.processor.*;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

/**
 * Handler responsible for multiple products deletion.
 */
@Slf4j
@Component
class DeleteManyProductsHandler extends ProductHandler {

    private final ProductAsyncHandler asyncHandler;

    DeleteManyProductsHandler(final ProductRepository repository, final ProductMapper mapper, final PriceConverter priceConverter, final ProductAsyncHandler asyncHandler) {
        super(repository, mapper, priceConverter);

        this.asyncHandler = asyncHandler;
    }

    @Override
    public Type getType() {
        return Type.DELETE_MANY_PRODUCTS;
    }

    @Override
    public ProcessorHandler.Response handle(final ProcessorHandler.Request request) {
        try {
            if (request instanceof ProductHandler.Request findRequest) {
                final var now = Instant.now();
                final var securityContext = findRequest.getSecurityContext();
                final var chain = SecuredChainCommandExecution.build(
                        securityContext,
                        new FindProductsToRemove(repository, asyncHandler, now),
                        new DeleteMultipleProducts(repository, asyncHandler, now),
                        new SaveDeletedProducts(repository, asyncHandler),
                        new AsyncProductsDelete(repository, asyncHandler)
                );

                return Response.builder()
                        .listedResponse((List<Product>) chain.handleRequest(request.getRequest()))
                        .build();
            }
            throw new ProcessorHandler.ProcessorHandlerException(ProductExceptionMessage.PRODUCTS_CANNOT_BE_DELETED.getMessage());
        } catch (final ApiException exception) {
            throw exception;
        } catch (final Exception exception) {
            log.error("Unknown find single order error occurred.", exception);
            throw new ApiConflictException(ProductExceptionMessage.PRODUCTS_CANNOT_BE_DELETED.withParameters(request.getId()), exception);
        }
    }

    @Override
    public ProcessorHandler.Response handleDecorated(final ProcessorHandler.Request request) {
        return null;
    }

}
