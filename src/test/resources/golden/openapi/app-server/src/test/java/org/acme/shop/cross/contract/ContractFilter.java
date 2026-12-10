package org.acme.shop.cross.contract;

import com.atlassian.oai.validator.model.Request;
import com.atlassian.oai.validator.report.ValidationReport;
import com.atlassian.oai.validator.restassured.RestAssuredRequest;
import com.atlassian.oai.validator.restassured.RestAssuredResponse;
import io.restassured.filter.Filter;
import io.restassured.filter.FilterContext;
import io.restassured.response.Response;
import io.restassured.specification.FilterableRequestSpecification;
import io.restassured.specification.FilterableResponseSpecification;

import java.net.URI;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Layer 4 of the Contract test: validates every exchange of the booted tests against the spec whose paths match it,
 * and records it for {@link ContractCoverageTest}. Registered once by {@link ContractCallback}.
 */
public final class ContractFilter implements Filter {

    static final ContractFilter INSTANCE = new ContractFilter();

    /** Whether the running test is an {@link InvalidInput} test; set by {@link ContractCallback} before each test. */
    static volatile boolean invalidInput;

    private ContractFilter() {
    }

    @Override
    public Response filter(FilterableRequestSpecification request, FilterableResponseSpecification responseSpec, FilterContext ctx) {
        Response response = ctx.next(request, responseSpec);
        String verb = request.getMethod();
        String path = URI.create(request.getURI()).getRawPath();
        int status = response.getStatusCode();
        if (path.startsWith("/openapi/") || path.startsWith("/q/")) {
            return response; // the specs themselves and the development tools, not the API
        }
        Optional<Map.Entry<Contract, String>> match = Contract.matching(path);
        boolean documented = match.isPresent()
            && match.get().getKey().operation(verb, match.get().getValue())
                .map(operation -> operation.getResponses().containsKey(String.valueOf(status)))
                .orElse(false);
        if (!documented) {
            String exchange = Contract.exchange(verb, match.map(Map.Entry::getValue).orElse(path), status);
            if (!invalidInput) {
                Contract.UNDOCUMENTED.add(exchange);
            }
            return response;
        }
        Contract contract = match.get().getKey();
        String exchange = Contract.exchange(verb, match.get().getValue(), status);
        contract.seen.add(exchange);
        Request validated = RestAssuredRequest.of(request);
        ValidationReport report = invalidInput
            ? contract.validator.validateResponse(path, Request.Method.valueOf(verb), RestAssuredResponse.of(response))
            : contract.validator.validate(validated, RestAssuredResponse.of(response));
        if (report.hasErrors()) {
            throw new AssertionError(exchange + " does not conform to " + contract.module + ".yaml:\n" + report.getMessages().stream()
                .filter(message -> message.getLevel() == ValidationReport.Level.ERROR)
                .map(message -> "  " + message.getKey() + ": " + message.getMessage())
                .collect(Collectors.joining("\n")));
        }
        return response;
    }
}
