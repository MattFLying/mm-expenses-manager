package mm.expenses.manager.product.processor.find;

import mm.expenses.manager.common.utils.security.Permission;
import mm.expenses.manager.product.core.Product;
import mm.expenses.manager.product.core.ProductRepository;
import mm.expenses.manager.product.processor.GeneralSecuredProductChain;

import java.util.UUID;

/**
 * Default abstraction to build chains of responsibility for {@link Product} single find process.
 */
abstract sealed class FindProductByIdChain extends GeneralSecuredProductChain<UUID, Product> permits FindProductById {

    FindProductByIdChain(final ProductRepository repository) {
        super(repository);

        this.ownPermission = Permission.getOwnProductInfo;
        this.fullPermission = Permission.getProductInfo;
    }

}
