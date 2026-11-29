package mm.expenses.manager.product.processor.update;

import mm.expenses.manager.common.utils.security.Permission;
import mm.expenses.manager.product.api.product.model.UpdateProductRequest;
import mm.expenses.manager.product.core.Product;
import mm.expenses.manager.product.core.ProductRepository;
import mm.expenses.manager.product.processor.GeneralSecuredProductChain;

/**
 * Default abstraction to build chains of responsibility for {@link Product} update process.
 */
abstract sealed class UpdateProductChain extends GeneralSecuredProductChain<UpdateProductRequest, Product> permits ValidateRequestedProductUpdates, FindProductToUpdate, UpdateProductData, SaveUpdatedProduct, AsyncProductUpdate {

    UpdateProductChain(final ProductRepository repository) {
        super(repository);

        this.ownPermission = Permission.updateOwnProduct;
        this.fullPermission = Permission.updateProduct;
    }

}
