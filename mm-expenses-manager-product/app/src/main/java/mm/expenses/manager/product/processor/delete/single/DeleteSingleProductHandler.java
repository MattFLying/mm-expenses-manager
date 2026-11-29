package mm.expenses.manager.product.processor.delete.single;

import lombok.extern.slf4j.Slf4j;
import mm.expenses.manager.common.exceptions.api.ApiConflictException;
import mm.expenses.manager.common.exceptions.api.ApiException;
import mm.expenses.manager.common.utils.processor.ProcessorHandler;
import mm.expenses.manager.common.web.chain.SecuredChainCommandExecution;
import mm.expenses.manager.product.core.ProductAsyncHandler;
import mm.expenses.manager.product.core.ProductMapper;
import mm.expenses.manager.product.core.ProductRepository;
import mm.expenses.manager.product.currency.PriceConverter;
import mm.expenses.manager.product.exception.ProductExceptionMessage;
import mm.expenses.manager.product.processor.*;
import org.springframework.stereotype.Component;

import java.time.Instant;

/**
 * Handler responsible for single product deletion.
 */
@Slf4j
@Component
class DeleteSingleProductHandler extends ProductHandler {

    private final ProductAsyncHandler asyncHandler;

    DeleteSingleProductHandler(final ProductRepository repository, final ProductMapper mapper, final PriceConverter priceConverter, final ProductAsyncHandler asyncHandler) {
        super(repository, mapper, priceConverter);

        this.asyncHandler = asyncHandler;
    }

    @Override
    public Type getType() {
        return Type.DELETE_SINGLE_PRODUCT;
    }

    @Override
    public ProcessorHandler.Response handle(final ProcessorHandler.Request request) {
        try {
            if (request instanceof ProductHandler.Request findRequest) {
                final var now = Instant.now();
                final var securityContext = findRequest.getSecurityContext();
                final var chain = SecuredChainCommandExecution.build(
                        securityContext,
                        new FindProductToRemove(repository, asyncHandler, now),
                        new DeleteSingleProduct(repository, asyncHandler, now),
                        new SaveDeletedProduct(repository, asyncHandler),
                        new AsyncProductDelete(repository, asyncHandler)
                );

                return Response.builder()
                        .response(chain.handleRequest(findRequest.getId()))
                        .build();
            }
            throw new ProcessorHandler.ProcessorHandlerException(ProductExceptionMessage.PRODUCT_CANNOT_BE_FOUND.getMessage());
        } catch (final ApiException exception) {
            throw exception;
        } catch (final Exception exception) {
            log.error("Unknown find single order error occurred.", exception);
            throw new ApiConflictException(ProductExceptionMessage.PRODUCT_CANNOT_BE_FOUND.withParameters(request.getId()), exception);
        }
    }

    @Override
    public ProcessorHandler.Response handleDecorated(final ProcessorHandler.Request request) {
        return null;
    }

}
