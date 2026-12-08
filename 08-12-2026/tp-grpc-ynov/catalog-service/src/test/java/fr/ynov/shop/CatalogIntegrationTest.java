package fr.ynov.shop;

import fr.ynov.shop.proto.v1.*;
import io.grpc.*;
import io.grpc.inprocess.*;
import org.junit.jupiter.api.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class CatalogIntegrationTest {
    Server server; ManagedChannel channel; CatalogServiceGrpc.CatalogServiceBlockingStub client;
    @BeforeEach void start() throws Exception {
        String name=InProcessServerBuilder.generateName();
        server=InProcessServerBuilder.forName(name).directExecutor().addService(new CatalogGrpcService()).build().start();
        channel=InProcessChannelBuilder.forName(name).directExecutor().build(); client=CatalogServiceGrpc.newBlockingStub(channel);
    }
    @AfterEach void stop() { channel.shutdownNow(); server.shutdownNow(); }
    @Test void produitEtStreaming() {
        assertEquals(3290,client.getProduct(ProductRequest.newBuilder().setSku("BOOK-001").build()).getPrice().getCents());
        List<Product> books=new ArrayList<>(); client.listProducts(ProductFilter.newBuilder().setCategory("livre").build()).forEachRemaining(books::add);
        assertEquals(2,books.size());
    }
    @Test void erreurs() {
        assertEquals(Status.Code.INVALID_ARGUMENT,assertThrows(StatusRuntimeException.class,()->client.getProduct(ProductRequest.getDefaultInstance())).getStatus().getCode());
        assertEquals(Status.Code.NOT_FOUND,assertThrows(StatusRuntimeException.class,()->client.getProduct(ProductRequest.newBuilder().setSku("absent").build())).getStatus().getCode());
    }
}
