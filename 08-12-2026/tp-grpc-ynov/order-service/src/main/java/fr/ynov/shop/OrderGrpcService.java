package fr.ynov.shop;

import fr.ynov.shop.proto.v1.*;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.stub.StreamObserver;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.grpc.server.service.GrpcService;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

@GrpcService
public class OrderGrpcService extends OrderServiceGrpc.OrderServiceImplBase {
    private final CatalogServiceGrpc.CatalogServiceBlockingStub catalog;
    private final InventoryServiceGrpc.InventoryServiceBlockingStub inventory;
    private final long timeoutMs;
    private final Map<String, Order> orders = new ConcurrentHashMap<>();
    public OrderGrpcService(CatalogServiceGrpc.CatalogServiceBlockingStub catalog, InventoryServiceGrpc.InventoryServiceBlockingStub inventory,
                            @Value("${shop.timeout-ms:2000}") long timeoutMs) {
        if (timeoutMs < 1 || timeoutMs > 2000) throw new IllegalArgumentException("shop.timeout-ms doit être entre 1 et 2000");
        this.catalog = catalog; this.inventory = inventory; this.timeoutMs = timeoutMs;
    }
    private static StatusRuntimeException source(String service, StatusRuntimeException e) {
        Status s = e.getStatus();
        return s.withDescription(service + ": " + (s.getDescription() == null ? s.getCode().name() : s.getDescription())).asRuntimeException();
    }
    private Order create(CreateOrderRequest request) {
        if (request.getCustomer().isBlank() || request.getLinesCount() == 0)
            throw Status.INVALID_ARGUMENT.withDescription("Client et au moins une ligne obligatoires").asRuntimeException();
        for (StockLine line : request.getLinesList()) {
            if (line.getSku().isBlank() || line.getQuantity() <= 0)
                throw Status.INVALID_ARGUMENT.withDescription("SKU et quantité positive obligatoires").asRuntimeException();
        }
        List<Product> products = new ArrayList<>();
        List<Long> totals = new ArrayList<>(); long sum = 0;
        for (StockLine line : request.getLinesList()) {
            Product p;
            try { p = catalog.withDeadlineAfter(timeoutMs, TimeUnit.MILLISECONDS).getProduct(ProductRequest.newBuilder().setSku(line.getSku()).build()); }
            catch (StatusRuntimeException e) { throw source("catalog-service", e); }
            try {
                long total = Math.multiplyExact(p.getPrice().getCents(), (long)line.getQuantity());
                sum = Math.addExact(sum, total); totals.add(total); products.add(p);
            } catch (ArithmeticException e) { throw Status.INVALID_ARGUMENT.withDescription("Montant trop élevé").asRuntimeException(); }
        }
        ReserveBatchResponse reservations;
        try { reservations = inventory.withDeadlineAfter(timeoutMs, TimeUnit.MILLISECONDS).reserveBatch(ReserveBatchRequest.newBuilder().addAllLines(request.getLinesList()).build()); }
        catch (StatusRuntimeException e) { throw source("inventory-service", e); }
        Order.Builder order = Order.newBuilder().setOrderId(UUID.randomUUID().toString()).setCustomer(request.getCustomer())
                .setCreatedAt(Instant.now().toString()).setStatus("CREATED")
                .setTotal(Money.newBuilder().setCents(sum).setCurrency("EUR"));
        for (int i=0; i<request.getLinesCount(); i++) {
            StockLine line = request.getLines(i); Product p = products.get(i);
            order.addLines(OrderLine.newBuilder().setSku(line.getSku()).setQuantity(line.getQuantity()).setProductName(p.getName())
                    .setUnitPrice(p.getPrice()).setLineTotal(Money.newBuilder().setCents(totals.get(i)).setCurrency("EUR"))
                    .setReservationId(reservations.getReservations(i).getReservationId()));
        }
        Order result = order.build(); orders.put(result.getOrderId(), result); return result;
    }
    @Override public void createOrder(CreateOrderRequest request, StreamObserver<Order> out) {
        try { out.onNext(create(request)); out.onCompleted(); }
        catch (StatusRuntimeException e) { out.onError(e); }
    }
    @Override public void getOrder(OrderRequest request, StreamObserver<Order> out) {
        Order order = orders.get(request.getOrderId());
        if (order == null) { out.onError(Status.NOT_FOUND.withDescription("Commande introuvable").asRuntimeException()); return; }
        out.onNext(order); out.onCompleted();
    }
    @Override public StreamObserver<CreateOrderRequest> createOrders(StreamObserver<OrderResult> out) {
        return new StreamObserver<>() {
            @Override public void onNext(CreateOrderRequest request) {
                try { out.onNext(OrderResult.newBuilder().setOrder(create(request)).build()); }
                catch (StatusRuntimeException e) {
                    Status status = e.getStatus();
                    out.onNext(OrderResult.newBuilder().setError(OrderError.newBuilder().setCode(status.getCode().value())
                            .setCodeName(status.getCode().name()).setMessage(status.getDescription() == null ? "" : status.getDescription())).build());
                }
            }
            @Override public void onError(Throwable error) { }
            @Override public void onCompleted() { out.onCompleted(); }
        };
    }
}
