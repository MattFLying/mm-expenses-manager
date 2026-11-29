package mm.expenses.manager.product.processor.delete.many;

import mm.expenses.manager.common.utils.security.Permission;
import mm.expenses.manager.product.core.Product;
import mm.expenses.manager.product.core.ProductRepository;
import mm.expenses.manager.product.processor.GeneralSecuredProductChain;

import java.util.List;

/**
 * Default abstraction to build chains of responsibility for {@link Product}s deletion process.
 */
abstract sealed class DeleteMultipleProductsChain<Request> extends GeneralSecuredProductChain<Request, List<Product>> permits FindProductsToRemove, DeleteMultipleProducts, SaveDeletedProducts, AsyncProductsDelete {

    DeleteMultipleProductsChain(final ProductRepository repository) {
        super(repository);

        this.ownPermission = Permission.deleteOwnProduct;
        this.fullPermission = Permission.deleteProduct;
    }

}
