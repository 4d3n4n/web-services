package fr.ynov.shop;

import io.grpc.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.grpc.server.GlobalServerInterceptor;
import org.springframework.stereotype.Component;
import java.util.concurrent.TimeUnit;

@Component @GlobalServerInterceptor
public class LoggingInterceptor implements ServerInterceptor {
    private static final Logger log = LoggerFactory.getLogger(LoggingInterceptor.class);
    @Override public <ReqT, RespT> ServerCall.Listener<ReqT> interceptCall(ServerCall<ReqT, RespT> call, Metadata headers, ServerCallHandler<ReqT, RespT> next) {
        long start = System.nanoTime();
        ServerCall<ReqT, RespT> wrapped = new ForwardingServerCall.SimpleForwardingServerCall<>(call) {
            @Override public void close(Status status, Metadata trailers) {
                log.info("gRPC {} status={} duree={}ms", call.getMethodDescriptor().getFullMethodName(), status.getCode(), TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start));
                super.close(status, trailers);
            }
        };
        return next.startCall(wrapped, headers);
    }
}
