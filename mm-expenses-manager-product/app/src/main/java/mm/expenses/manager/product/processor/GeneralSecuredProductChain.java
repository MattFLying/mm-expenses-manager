package mm.expenses.manager.product.processor;

import lombok.RequiredArgsConstructor;
import mm.expenses.manager.common.exceptions.api.ApiNotFoundException;
import mm.expenses.manager.common.utils.security.Permission;
import mm.expenses.manager.common.web.chain.SecuredChainCommandExecution;
import mm.expenses.manager.common.web.exception.security.ApiForbiddenException;
import mm.expenses.manager.product.core.Product;
import mm.expenses.manager.product.core.ProductFilterViewRepository;
import mm.expenses.manager.product.core.ProductRepository;
import mm.expenses.manager.product.exception.ProductExceptionMessage;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * General secured product's chain to be used by chain commands that requires some common security actions.
 */
@RequiredArgsConstructor
public abstract class GeneralSecuredProductChain<Request, Response> extends SecuredChainCommandExecution<Request, Response> {

    protected final ProductRepository repository;
    protected final ProductFilterViewRepository viewRepository;

    protected Permission fullPermission;
    protected Permission ownPermission;

    protected GeneralSecuredProductChain(final ProductRepository repository) {
        this(repository, null);
    }

    protected GeneralSecuredProductChain(final ProductFilterViewRepository viewRepository) {
        this(null, viewRepository);
    }

    protected Product findProductById(final UUID id, final boolean isDeletedFlag) {
        if (isSecured()) {
            final var permissions = getPermissions();
            if (permissions.contains(fullPermission)) {
                return findById(id, isDeletedFlag);
            }
            if (permissions.contains(ownPermission)) {
                final var createdBy = getUserId();
                return repository.findByIdAndCreatedByAndIsDeleted(id, createdBy, isDeletedFlag).orElseThrow(() -> new ApiNotFoundException(ProductExceptionMessage.PRODUCT_NOT_FOUND.withParameters(id)));
            }
            throw new ApiForbiddenException(ProductExceptionMessage.PRODUCT_NO_PERMISSION);
        }
        return findById(id, isDeletedFlag);
    }

    protected List<Product> findProductsByIds(final Set<UUID> ids, final boolean isDeletedFlag) {
        if (isSecured()) {
            final var permissions = getPermissions();
            if (permissions.contains(Permission.deleteOrder)) {
                return findByIds(ids, isDeletedFlag);
            }
            if (permissions.contains(Permission.deleteOwnOrder)) {
                final var createdBy = getUserId();
                return repository.findAllByIdInAndCreatedByAndIsDeleted(ids, createdBy, isDeletedFlag);
            }
            throw new ApiForbiddenException(ProductExceptionMessage.PRODUCT_NO_PERMISSION);
        }
        return findByIds(ids, isDeletedFlag);
    }

    private Product findById(final UUID id, final boolean isDeletedFlag) {
        return repository.findByIdAndIsDeleted(id, isDeletedFlag).orElseThrow(() -> new ApiNotFoundException(ProductExceptionMessage.PRODUCT_NOT_FOUND.withParameters(id)));
    }

    private List<Product> findByIds(final Set<UUID> ids, final boolean isDeletedFlag) {
        return repository.findAllByIdInAndIsDeleted(ids, isDeletedFlag);
    }

}
