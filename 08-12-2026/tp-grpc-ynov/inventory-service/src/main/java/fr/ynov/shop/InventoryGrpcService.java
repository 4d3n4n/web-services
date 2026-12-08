package fr.ynov.shop;

import fr.ynov.shop.proto.v1.*;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.stub.StreamObserver;
import org.springframework.grpc.server.service.GrpcService;
import java.util.*;

@GrpcService
public class InventoryGrpcService extends InventoryServiceGrpc.InventoryServiceImplBase {
    private final Map<String, Integer> stock = new HashMap<>(Map.of("BOOK-001",10,"BOOK-002",3,"ELEC-001",5,"ELEC-002",0,"CLOT-001",20));
    private static void validate(StockLine line) {
        if (line.getSku().isBlank() || line.getQuantity() <= 0)
            throw Status.INVALID_ARGUMENT.withDescription("SKU obligatoire et quantité strictement positive").asRuntimeException();
    }
    @Override public void getStock(StockRequest request, StreamObserver<StockLevel> out) {
        if (request.getSku().isBlank()) { out.onError(Status.INVALID_ARGUMENT.withDescription("SKU vide").asRuntimeException()); return; }
        synchronized (stock) { out.onNext(StockLevel.newBuilder().setSku(request.getSku()).setQuantity(stock.getOrDefault(request.getSku(),0)).build()); }
        out.onCompleted();
    }
    @Override public void reserve(StockLine line, StreamObserver<Reservation> out) {
        try { out.onNext(reserveAll(List.of(line)).getReservations(0)); out.onCompleted(); }
        catch (StatusRuntimeException e) { out.onError(e); }
    }
    @Override public void reserveBatch(ReserveBatchRequest request, StreamObserver<ReserveBatchResponse> out) {
        try { out.onNext(reserveAll(request.getLinesList())); out.onCompleted(); }
        catch (StatusRuntimeException e) { out.onError(e); }
    }
    // Un seul verrou protège la vérification ET la modification de toutes les lignes.
    private ReserveBatchResponse reserveAll(List<StockLine> lines) {
        if (lines.isEmpty()) throw Status.INVALID_ARGUMENT.withDescription("Aucune ligne").asRuntimeException();
        Map<String,Long> totals = new LinkedHashMap<>();
        for (StockLine line : lines) { validate(line); totals.merge(line.getSku(), (long)line.getQuantity(), Long::sum); }
        synchronized (stock) {
            totals.forEach((sku,qty) -> {
                if (qty > stock.getOrDefault(sku,0)) throw Status.FAILED_PRECONDITION.withDescription("Stock insuffisant : " + sku).asRuntimeException();
            });
            ReserveBatchResponse.Builder result = ReserveBatchResponse.newBuilder();
            for (StockLine line : lines) {
                int remaining = stock.get(line.getSku()) - line.getQuantity();
                stock.put(line.getSku(), remaining);
                result.addReservations(Reservation.newBuilder().setSku(line.getSku()).setQuantity(line.getQuantity()).setReservationId(UUID.randomUUID().toString()).setRemaining(remaining));
            }
            return result.build();
        }
    }
    @Override public StreamObserver<StockLine> replenish(StreamObserver<ReplenishSummary> out) {
        return new StreamObserver<>() {
            final Map<String,Long> additions = new LinkedHashMap<>(); int count; long units; boolean failed;
            @Override public void onNext(StockLine line) {
                if (failed) return;
                try { validate(line); count = Math.addExact(count,1); units = Math.addExact(units,line.getQuantity()); additions.merge(line.getSku(), (long)line.getQuantity(), Math::addExact); }
                catch (StatusRuntimeException | ArithmeticException e) { failed = true; out.onError(Status.INVALID_ARGUMENT.withDescription("Ligne de réapprovisionnement invalide").asRuntimeException()); }
            }
            @Override public void onError(Throwable t) { failed = true; }
            @Override public void onCompleted() {
                if (failed) return;
                synchronized (stock) {
                    for (var entry : additions.entrySet()) if (entry.getValue() + stock.getOrDefault(entry.getKey(),0) > Integer.MAX_VALUE) {
                        out.onError(Status.OUT_OF_RANGE.withDescription("Stock trop grand").asRuntimeException()); return;
                    }
                    ReplenishSummary.Builder result = ReplenishSummary.newBuilder().setLines(count).setTotalUnits(units);
                    additions.forEach((sku,qty) -> { int level = (int)(stock.getOrDefault(sku,0)+qty); stock.put(sku,level); result.addLevels(StockLevel.newBuilder().setSku(sku).setQuantity(level)); });
                    out.onNext(result.build());
                }
                out.onCompleted();
            }
        };
    }
}
