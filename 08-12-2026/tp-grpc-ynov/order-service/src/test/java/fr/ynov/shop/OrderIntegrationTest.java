package fr.ynov.shop;

import fr.ynov.shop.proto.v1.*;
import io.grpc.*;
import io.grpc.inprocess.*;
import io.grpc.stub.StreamObserver;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.jupiter.api.Assertions.*;

class OrderIntegrationTest {
    Server catalogServer, inventoryServer, orderServer;
    ManagedChannel catalogChannel, inventoryChannel, orderChannel;
    OrderServiceGrpc.OrderServiceBlockingStub client;
    final Map<String,Integer> stock = new ConcurrentHashMap<>();
    volatile boolean slow;
    @BeforeEach void start() throws Exception {
        stock.put("BOOK-001",10); stock.put("ELEC-001",5); stock.put("BOOK-002",3);
        String cat=InProcessServerBuilder.generateName(), inv=InProcessServerBuilder.generateName(), ord=InProcessServerBuilder.generateName();
        catalogServer=InProcessServerBuilder.forName(cat).addService(new CatalogServiceGrpc.CatalogServiceImplBase() {
            @Override public void getProduct(ProductRequest request, StreamObserver<Product> out) {
                if(slow) try {Thread.sleep(400);} catch(InterruptedException e) {Thread.currentThread().interrupt();}
                long cents=switch(request.getSku()) {case "BOOK-001" -> 3290; case "BOOK-002" -> 4590; case "ELEC-001" -> 8990; default -> -1;};
                if(cents<0){out.onError(Status.NOT_FOUND.withDescription("inconnu").asRuntimeException());return;}
                out.onNext(Product.newBuilder().setSku(request.getSku()).setName(request.getSku()).setPrice(Money.newBuilder().setCents(cents).setCurrency("EUR")).build()); out.onCompleted();
            }
        }).build().start();
        inventoryServer=InProcessServerBuilder.forName(inv).directExecutor().addService(new InventoryServiceGrpc.InventoryServiceImplBase(){
            @Override public void reserveBatch(ReserveBatchRequest request, StreamObserver<ReserveBatchResponse> out){
                synchronized(stock){
                    for(var line:request.getLinesList()) if(stock.getOrDefault(line.getSku(),0)<line.getQuantity()){out.onError(Status.FAILED_PRECONDITION.withDescription("insuffisant").asRuntimeException());return;}
                    var b=ReserveBatchResponse.newBuilder();
                    for(var line:request.getLinesList()){stock.compute(line.getSku(),(k,v)->v-line.getQuantity());b.addReservations(Reservation.newBuilder().setSku(line.getSku()).setQuantity(line.getQuantity()).setReservationId(UUID.randomUUID().toString()));}
                    out.onNext(b.build());out.onCompleted();
                }
            }
        }).build().start();
        catalogChannel=InProcessChannelBuilder.forName(cat).build(); inventoryChannel=InProcessChannelBuilder.forName(inv).directExecutor().build();
        var service=new OrderGrpcService(CatalogServiceGrpc.newBlockingStub(catalogChannel),InventoryServiceGrpc.newBlockingStub(inventoryChannel),100);
        orderServer=InProcessServerBuilder.forName(ord).addService(service).build().start();
        orderChannel=InProcessChannelBuilder.forName(ord).build(); client=OrderServiceGrpc.newBlockingStub(orderChannel);
    }
    @AfterEach void stop(){orderChannel.shutdownNow();catalogChannel.shutdownNow();inventoryChannel.shutdownNow();orderServer.shutdownNow();catalogServer.shutdownNow();inventoryServer.shutdownNow();}
    static StockLine line(String sku,int qty){return StockLine.newBuilder().setSku(sku).setQuantity(qty).build();}
    static CreateOrderRequest request(StockLine... lines){return CreateOrderRequest.newBuilder().setCustomer("Alice").addAllLines(List.of(lines)).build();}
    @Test void creationEtConsultation(){
        Order order=client.createOrder(request(line("BOOK-001",2),line("ELEC-001",1)));
        assertEquals(15570,order.getTotal().getCents()); assertEquals(8,stock.get("BOOK-001"));
        assertFalse(order.getLines(0).getReservationId().isBlank());
        assertEquals(order,client.getOrder(OrderRequest.newBuilder().setOrderId(order.getOrderId()).build()));
        assertEquals(Status.Code.NOT_FOUND,assertThrows(StatusRuntimeException.class,()->client.getOrder(OrderRequest.newBuilder().setOrderId("absente").build())).getStatus().getCode());
    }
    @Test void erreursEtPasDeReservationPartielle(){
        var missing=assertThrows(StatusRuntimeException.class,()->client.createOrder(request(line("INCONNU",1))));
        assertEquals(Status.Code.NOT_FOUND,missing.getStatus().getCode()); assertTrue(missing.getStatus().getDescription().contains("catalog-service"));
        var insuffisant=assertThrows(StatusRuntimeException.class,()->client.createOrder(request(line("BOOK-001",1),line("BOOK-002",5))));
        assertEquals(Status.Code.FAILED_PRECONDITION,insuffisant.getStatus().getCode()); assertTrue(insuffisant.getStatus().getDescription().contains("inventory-service"));
        assertEquals(10,stock.get("BOOK-001"));
        assertEquals(Status.Code.INVALID_ARGUMENT,assertThrows(StatusRuntimeException.class,()->client.createOrder(request())).getStatus().getCode());
    }
    @Test void fluxContinueApresErreur() throws Exception {
        CountDownLatch done=new CountDownLatch(1); List<OrderResult> results=new CopyOnWriteArrayList<>(); AtomicReference<Throwable> failure=new AtomicReference<>();
        var stream=OrderServiceGrpc.newStub(orderChannel).createOrders(new StreamObserver<>(){
            public void onNext(OrderResult result){results.add(result);} public void onError(Throwable e){failure.set(e);done.countDown();} public void onCompleted(){done.countDown();}
        });
        stream.onNext(request(line("BOOK-001",1))); stream.onNext(request()); stream.onNext(request(line("ELEC-001",1))); stream.onCompleted();
        assertTrue(done.await(3,TimeUnit.SECONDS)); assertNull(failure.get()); assertEquals(3,results.size());
        assertTrue(results.get(0).hasOrder()); assertEquals("INVALID_ARGUMENT",results.get(1).getError().getCodeName()); assertTrue(results.get(2).hasOrder());
    }
    @Test void catalogueIndisponible() throws Exception {
        catalogServer.shutdownNow().awaitTermination(2, TimeUnit.SECONDS);
        var e=assertThrows(StatusRuntimeException.class,()->client.createOrder(request(line("BOOK-001",1))));
        assertEquals(Status.Code.UNAVAILABLE,e.getStatus().getCode());
        assertTrue(e.getStatus().getDescription().contains("catalog-service"));
        assertEquals(10,stock.get("BOOK-001"));
    }
    @Test void delai(){
        slow=true;
        var timeout=assertThrows(StatusRuntimeException.class,()->client.createOrder(request(line("BOOK-001",1))));
        assertEquals(Status.Code.DEADLINE_EXCEEDED,timeout.getStatus().getCode()); assertTrue(timeout.getStatus().getDescription().contains("catalog-service"));
        assertEquals(10,stock.get("BOOK-001"));
    }
}
