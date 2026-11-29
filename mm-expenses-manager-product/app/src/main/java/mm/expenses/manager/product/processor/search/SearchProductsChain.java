package mm.expenses.manager.product.processor.search;

import mm.expenses.manager.common.postgresql.filter.EntityFilter;
import mm.expenses.manager.common.utils.security.Permission;
import mm.expenses.manager.product.core.ProductFilterView;
import mm.expenses.manager.product.core.ProductFilterViewRepository;
import mm.expenses.manager.product.processor.GeneralSecuredProductChain;
import org.springframework.data.domain.Page;

/**
 * Default abstraction to build chains of responsibility for {@link ProductFilterView} search process.
 */
abstract sealed class SearchProductsChain extends GeneralSecuredProductChain<EntityFilter, Page<ProductFilterView>> permits PrepareSpecificationCriterias, SearchProductsByCriteria, ConvertPricesForSearchProducts, PrepareSearchProductsResult {

    SearchProductsChain(final ProductFilterViewRepository repository) {
        super(null, repository);

        this.ownPermission = Permission.getOwnProductsInfo;
        this.fullPermission = Permission.getProductsInfo;
    }

}
