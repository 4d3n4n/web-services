package fr.ynov.shop;

import fr.ynov.shop.proto.v1.*;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import org.springframework.grpc.server.service.GrpcService;
import java.util.List;

@GrpcService
public class CatalogGrpcService extends CatalogServiceGrpc.CatalogServiceImplBase {
    private final List<Product> products = List.of(
        product("BOOK-001", "Clean Architecture", "Architecture logicielle", "livre", 3290),
        product("BOOK-002", "Designing Data-Intensive Applications", "Systèmes de données", "livre", 4590),
        product("ELEC-001", "Clavier mécanique", "Clavier", "electronique", 8990),
        product("ELEC-002", "Souris sans fil", "Souris", "electronique", 2990),
        product("CLOT-001", "Sweat gRPC", "Sweat", "vetement", 3900));
    private static Product product(String sku, String name, String description, String category, long cents) {
        return Product.newBuilder().setSku(sku).setName(name).setDescription(description).setCategory(category)
                .setPrice(Money.newBuilder().setCents(cents).setCurrency("EUR")).build();
    }
    @Override public void getProduct(ProductRequest request, StreamObserver<Product> out) {
        if (request.getSku().isBlank()) { out.onError(Status.INVALID_ARGUMENT.withDescription("SKU vide").asRuntimeException()); return; }
        Product p = products.stream().filter(x -> x.getSku().equals(request.getSku())).findFirst().orElse(null);
        if (p == null) { out.onError(Status.NOT_FOUND.withDescription("Produit introuvable : " + request.getSku()).asRuntimeException()); return; }
        out.onNext(p); out.onCompleted();
    }
    @Override public void listProducts(ProductFilter request, StreamObserver<Product> out) {
        products.stream().filter(p -> request.getCategory().isBlank() || p.getCategory().equalsIgnoreCase(request.getCategory()))
                .forEach(out::onNext);
        out.onCompleted();
    }
}
