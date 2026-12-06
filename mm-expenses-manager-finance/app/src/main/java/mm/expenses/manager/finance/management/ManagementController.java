package mm.expenses.manager.finance.management;

import lombok.RequiredArgsConstructor;
import mm.expenses.manager.common.exceptions.api.ApiBadRequestException;
import mm.expenses.manager.common.mongodb.pagination.PaginationHelper;
import mm.expenses.manager.finance.api.management.ManagementApi;
import mm.expenses.manager.finance.api.management.model.ExchangeRatesTrailsPage;
import mm.expenses.manager.finance.api.management.model.OperationType;
import mm.expenses.manager.finance.api.management.model.StateType;
import mm.expenses.manager.finance.exception.FinanceExceptionMessage;
import mm.expenses.manager.finance.exchangerate.ExchangeRateService;
import mm.expenses.manager.finance.exchangerate.trail.ExchangeRateTrailService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.Objects;

@RestController
@RequiredArgsConstructor
@RequestMapping(value = ManagementController.PUBLIC_API_URL)
class ManagementController implements ManagementApi {

    static final String PUBLIC_API_URL = "/api/v1";

    private final ExchangeRateService exchangeRateService;
    private final ExchangeRateTrailService exchangeRateTrailService;
    private final TrailMapper mapper;
    private final PaginationHelper pagination;

    @Override
    @PreAuthorize("hasAnyAuthority('updateHistoricExchangeRates', 'updateHistoricalExchangeRates')")
    @PostMapping(value = "/management/exchange-rates/history-update")
    public void fetchAndSaveHistoricCurrencies() {
        exchangeRateService.historyUpdate();
        ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    @Override
    @PreAuthorize("hasAnyAuthority('getExchangeRateOperationsHistory', 'getExchangeRateHistoricalOperations')")
    @GetMapping(value = "/management/exchange-rates/trails", produces = MediaType.APPLICATION_JSON_VALUE)
    public ExchangeRatesTrailsPage findAllTrails(@RequestParam(value = "pageNumber", required = false) Integer pageNumber,
                                                 @RequestParam(value = "pageSize", required = false) Integer pageSize,
                                                 @RequestParam(value = "date", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                                                 @RequestParam(value = "operation", required = false) OperationType operation,
                                                 @RequestParam(value = "state", required = false) StateType state) {
        if ((Objects.nonNull(pageNumber) && Objects.isNull(pageSize)) || (Objects.isNull(pageNumber) && Objects.nonNull(pageSize))) {
            throw new ApiBadRequestException(FinanceExceptionMessage.PAGE_SIZE_AND_PAGE_NUMBER_MUST_BE_FILLED);
        }

        return mapper.mapToPageResponse(exchangeRateTrailService.findTrails(date, mapper.map(operation), mapper.map(state), pagination.getPageable(pageNumber, pageSize)));
    }

}
