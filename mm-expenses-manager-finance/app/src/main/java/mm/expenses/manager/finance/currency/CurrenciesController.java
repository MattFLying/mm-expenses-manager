package mm.expenses.manager.finance.currency;

import lombok.RequiredArgsConstructor;
import mm.expenses.manager.finance.api.currency.CurrenciesApi;
import mm.expenses.manager.finance.api.currency.model.CurrencyDto;
import mm.expenses.manager.finance.api.currency.model.CurrencyInfoDto;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping(value = CurrenciesController.PUBLIC_API_URL)
class CurrenciesController implements CurrenciesApi {

    static final String PUBLIC_API_URL = "/api/v1";

    private final CurrenciesService currenciesService;
    private final CurrencyMapper mapper;

    @Override
    @GetMapping(value = "/currencies", produces = MediaType.APPLICATION_JSON_VALUE)
    public CurrencyDto findAllAvailableCurrencyCodes() {
        return mapper.mapToCurrencyDto(currenciesService.getAllAvailableCurrencyCodes().stream().toList());
    }

    @Override
    @GetMapping(value = "/currencies/current", produces = MediaType.APPLICATION_JSON_VALUE)
    public CurrencyDto findCurrentCurrencyCode() {
        return mapper.mapToCurrencyDto(List.of(currenciesService.getCurrentCurrency().getCode()));
    }

    @Override
    @GetMapping(value = "/currencies/info", produces = MediaType.APPLICATION_JSON_VALUE)
    public CurrencyInfoDto findAllAvailableCurrenciesInformation() {
        return mapper.mapToCurrencyInfo(mapper.mapToCurrencyCodeDto(currenciesService.getAllAvailableCurrencies()));
    }

}
