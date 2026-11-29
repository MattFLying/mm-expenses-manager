package mm.expenses.manager.product.processor.delete.single;

import mm.expenses.manager.common.utils.security.Permission;
import mm.expenses.manager.product.core.Product;
import mm.expenses.manager.product.core.ProductRepository;
import mm.expenses.manager.product.processor.GeneralSecuredProductChain;

import java.util.UUID;

/**
 * Default abstraction to build chains of responsibility for multiple {@link Product}s deletion process.
 */
abstract sealed class DeleteProductByIdChain extends GeneralSecuredProductChain<UUID, Product> permits FindProductToRemove, DeleteSingleProduct, SaveDeletedProduct, AsyncProductDelete {

    DeleteProductByIdChain(final ProductRepository repository) {
        super(repository);

        this.ownPermission = Permission.deleteOwnProduct;
        this.fullPermission = Permission.deleteProduct;
    }

}
