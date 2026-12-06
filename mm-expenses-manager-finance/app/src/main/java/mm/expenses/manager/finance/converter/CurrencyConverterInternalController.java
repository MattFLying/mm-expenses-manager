package mm.expenses.manager.finance.converter;

import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import mm.expenses.manager.finance.api.calculations.model.CurrencyConversionRequest;
import mm.expenses.manager.finance.api.calculations.model.CurrencyConversionResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Hidden
@RestController
@RequiredArgsConstructor
@RequestMapping(value = CurrencyConverterInternalController.INTERNAL_API_URL)
class CurrencyConverterInternalController {

    static final String INTERNAL_API_URL = "/api/internal/system";

    private final CurrencyConverterService currencyConverterService;
    private final CurrencyConverterMapper mapper;

    @ResponseStatus(HttpStatus.OK)
    @PostMapping(value = "/calculations", produces = MediaType.APPLICATION_JSON_VALUE, consumes = MediaType.APPLICATION_JSON_VALUE)
    public List<CurrencyConversionResponse> convertMultipleRates(@Valid @RequestBody List<@Valid CurrencyConversionRequest> requests) {
        return mapper.map(currencyConverterService.convert(requests));
    }

}
