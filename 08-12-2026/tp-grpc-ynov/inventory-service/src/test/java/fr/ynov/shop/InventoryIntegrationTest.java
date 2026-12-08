package fr.ynov.shop;

import fr.ynov.shop.proto.v1.*;
import io.grpc.*;
import io.grpc.inprocess.*;
import io.grpc.stub.StreamObserver;
import org.junit.jupiter.api.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.jupiter.api.Assertions.*;

class InventoryIntegrationTest {
    Server server; ManagedChannel channel; InventoryServiceGrpc.InventoryServiceBlockingStub client;
    @BeforeEach void start() throws Exception {
        String name=InProcessServerBuilder.generateName();
        server=InProcessServerBuilder.forName(name).directExecutor().addService(new InventoryGrpcService()).build().start();
        channel=InProcessChannelBuilder.forName(name).directExecutor().build(); client=InventoryServiceGrpc.newBlockingStub(channel);
    }
    @AfterEach void stop() { channel.shutdownNow(); server.shutdownNow(); }
    static StockLine line(String sku,int n) { return StockLine.newBuilder().setSku(sku).setQuantity(n).build(); }
    int stock(String sku) { return client.getStock(StockRequest.newBuilder().setSku(sku).build()).getQuantity(); }
    @Test void reservationsAtomiquesEtErreurs() {
        assertEquals(0,stock("inconnu"));
        assertEquals(Status.Code.INVALID_ARGUMENT,assertThrows(StatusRuntimeException.class,()->client.reserve(line("BOOK-001",0))).getStatus().getCode());
        var request=ReserveBatchRequest.newBuilder().addLines(line("BOOK-001",1)).addLines(line("BOOK-002",5)).build();
        assertEquals(Status.Code.FAILED_PRECONDITION,assertThrows(StatusRuntimeException.class,()->client.reserveBatch(request)).getStatus().getCode());
        assertEquals(10,stock("BOOK-001"));
        var duplicate=ReserveBatchRequest.newBuilder().addLines(line("BOOK-002",2)).addLines(line("BOOK-002",2)).build();
        assertThrows(StatusRuntimeException.class,()->client.reserveBatch(duplicate)); assertEquals(3,stock("BOOK-002"));
    }
    @Test void fluxDeReapprovisionnement() throws Exception {
        CountDownLatch done=new CountDownLatch(1); AtomicReference<ReplenishSummary> result=new AtomicReference<>();
        var request=InventoryServiceGrpc.newStub(channel).replenish(new StreamObserver<>() {
            public void onNext(ReplenishSummary value){result.set(value);} public void onError(Throwable e){done.countDown(); fail(e);} public void onCompleted(){done.countDown();}
        });
        request.onNext(line("ELEC-002",5)); request.onNext(line("ELEC-002",3)); request.onNext(line("NEW-001",7)); request.onCompleted();
        assertTrue(done.await(2,TimeUnit.SECONDS)); assertEquals(3,result.get().getLines()); assertEquals(15,result.get().getTotalUnits());
        assertEquals(8,stock("ELEC-002")); assertEquals(7,stock("NEW-001"));
    }
    @Test void reservationsSimultanees() throws Exception {
        ExecutorService pool=Executors.newFixedThreadPool(2);
        try {
            Callable<Boolean> reserve=()->{try {client.reserve(line("BOOK-002",2)); return true;}catch(StatusRuntimeException e){return false;}};
            var results=pool.invokeAll(List.of(reserve,reserve));
            assertNotEquals(results.get(0).get(),results.get(1).get()); assertEquals(1,stock("BOOK-002"));
        } finally {pool.shutdownNow();}
    }
}
