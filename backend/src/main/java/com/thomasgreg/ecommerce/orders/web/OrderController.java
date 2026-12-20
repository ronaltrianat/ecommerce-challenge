package com.thomasgreg.ecommerce.orders.web;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.thomasgreg.ecommerce.orders.application.OrderLine;
import com.thomasgreg.ecommerce.orders.application.OrderPlacementService;
import com.thomasgreg.ecommerce.orders.application.OrderService;
import com.thomasgreg.ecommerce.orders.application.OrderViews.OrderSummary;
import com.thomasgreg.ecommerce.orders.application.OrderViews.OrderView;
import com.thomasgreg.ecommerce.orders.application.OrderViews.PlacedOrder;
import com.thomasgreg.ecommerce.orders.application.OrderViews.QuoteView;
import com.thomasgreg.ecommerce.orders.application.PlaceOrderCommand;
import com.thomasgreg.ecommerce.orders.domain.OrderStatus;
import com.thomasgreg.ecommerce.shared.CurrentUser;
import com.thomasgreg.ecommerce.shared.PageResponse;
import com.thomasgreg.ecommerce.shared.SortWhitelist;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/v1/orders")
@Tag(name = "Orders")
class OrderController {

	record LineRequest(@NotNull Long productId, @NotNull @Min(1) @Max(1000) Integer quantity) {
	}

	record CreateOrderRequest(@NotEmpty @Size(max = 50) List<@Valid LineRequest> items) {

		List<OrderLine> toLines() {
			return items.stream().map(i -> new OrderLine(i.productId(), i.quantity())).toList();
		}
	}

	record RandomOrderRequest(@Min(1) @Max(5) Integer itemCount) {
	}

	private static final SortWhitelist SORT = new SortWhitelist(Map.of("createdAt", "createdAt", "total", "total"),
			Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
	private static final String KEY_DOC = "Client-generated UUID. Repeating the same request with the same key returns the original order.";

	private final OrderPlacementService placement;
	private final OrderService orders;

	OrderController(OrderPlacementService placement, OrderService orders) {
		this.placement = placement;
		this.orders = orders;
	}

	@PostMapping
	@Operation(summary = "Place an order", description = "201 when created, 200 when the Idempotency-Key was already used (same order returned).",
			responses = { @ApiResponse(responseCode = "201", description = "Order created",
					content = @Content(mediaType = "application/json", schema = @Schema(implementation = OrderView.class))),
			@ApiResponse(responseCode = "200", description = "Idempotent replay: the order created by the first request",
					content = @Content(mediaType = "application/json", schema = @Schema(implementation = OrderView.class))) })
	ResponseEntity<OrderView> create(@Parameter(description = KEY_DOC) @RequestHeader("Idempotency-Key") UUID key,
			@Valid @RequestBody CreateOrderRequest request) {
		return respond(placement.place(PlaceOrderCommand.standard(CurrentUser.require().id(), key, request.toLines())));
	}

	@PostMapping("/random")
	@Operation(summary = "Place a random order (\"pedido aleatorio\")",
			description = "The server picks 1-5 active products that are in stock. The 50% discount applies only inside the promotion window.",
			responses = { @ApiResponse(responseCode = "201", description = "Order created",
					content = @Content(mediaType = "application/json", schema = @Schema(implementation = OrderView.class))),
			@ApiResponse(responseCode = "200", description = "Idempotent replay: the order created by the first request",
					content = @Content(mediaType = "application/json", schema = @Schema(implementation = OrderView.class))) })
	ResponseEntity<OrderView> createRandom(@Parameter(description = KEY_DOC) @RequestHeader("Idempotency-Key") UUID key,
			@Valid @RequestBody(required = false) RandomOrderRequest request) {
		int count = request == null || request.itemCount() == null ? 3 : request.itemCount();
		return respond(placement.place(PlaceOrderCommand.random(CurrentUser.require().id(), key, count)));
	}

	@PostMapping("/quote")
	@Operation(summary = "Price a basket without saving it", description = "Shows the discounts that would apply now.")
	QuoteView quote(@Valid @RequestBody CreateOrderRequest request) {
		return placement.quote(CurrentUser.require().id(), request.toLines());
	}

	@GetMapping
	@Operation(summary = "List orders", description = "Customers see their own; admins can filter by customerId.")
	PageResponse<OrderSummary> list(@RequestParam(required = false) Long customerId,
			@RequestParam(required = false) OrderStatus status,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
			@ParameterObject Pageable pageable) {
		return PageResponse.from(orders.list(customerId, status, from, to, SORT.apply(pageable)), s -> s);
	}

	@GetMapping("/{id}")
	OrderView get(@PathVariable long id) {
		return orders.get(id);
	}

	@PostMapping("/{id}/cancel")
	@Operation(summary = "Cancel an order and return its stock")
	OrderView cancel(@PathVariable long id) {
		return orders.cancel(id);
	}

	private static ResponseEntity<OrderView> respond(PlacedOrder placed) {
		return ResponseEntity.status(placed.replayed() ? HttpStatus.OK : HttpStatus.CREATED).body(placed.order());
	}

}
