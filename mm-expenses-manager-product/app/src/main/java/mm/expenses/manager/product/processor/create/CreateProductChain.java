package mm.expenses.manager.product.processor.create;

import mm.expenses.manager.common.utils.security.Permission;
import mm.expenses.manager.product.api.product.model.CreateProductRequest;
import mm.expenses.manager.product.core.Product;
import mm.expenses.manager.product.core.ProductRepository;
import mm.expenses.manager.product.processor.GeneralSecuredProductChain;

/**
 * Default abstraction to build chains of responsibility for {@link Product} creation process.
 */
abstract sealed class CreateProductChain extends GeneralSecuredProductChain<CreateProductRequest, Product> permits PrepareProductDetails, PrepareProductPrice, SaveCreatedProduct, AsyncProductCreation {

    CreateProductChain(final ProductRepository repository) {
        super(repository);

        this.ownPermission = Permission.createOwnProduct;
        this.fullPermission = Permission.createProduct;
    }

}
