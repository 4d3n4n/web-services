package fr.ynov.shop;

import fr.ynov.shop.proto.v1.*;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClientConfig {
    @Bean(name="catalogChannel", destroyMethod="shutdown")
    ManagedChannel catalogChannel(@Value("${shop.catalog-address}") String address) { return ManagedChannelBuilder.forTarget(address).usePlaintext().build(); }
    @Bean(name="inventoryChannel", destroyMethod="shutdown")
    ManagedChannel inventoryChannel(@Value("${shop.inventory-address}") String address) { return ManagedChannelBuilder.forTarget(address).usePlaintext().build(); }
    @Bean CatalogServiceGrpc.CatalogServiceBlockingStub catalogStub(@Qualifier("catalogChannel") ManagedChannel channel) { return CatalogServiceGrpc.newBlockingStub(channel); }
    @Bean InventoryServiceGrpc.InventoryServiceBlockingStub inventoryStub(@Qualifier("inventoryChannel") ManagedChannel channel) { return InventoryServiceGrpc.newBlockingStub(channel); }
}
