package com.pm.patientservice.outbox;

import io.opentelemetry.api.trace.propagation.W3CTraceContextPropagator;
import io.opentelemetry.context.Context;
import io.opentelemetry.context.propagation.TextMapGetter;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Keeps an event in the trace of the request that caused it, although it's sent later by a background job. */
final class TraceContext {

    private static final String TRACE_PARENT = "traceparent";

    private TraceContext() {
    }

    /** The current trace, or null if there isn't one. */
    static String current() {
        Map<String, String> headers = new HashMap<>();
        W3CTraceContextPropagator.getInstance().inject(Context.current(), headers, Map::put);
        return headers.get(TRACE_PARENT);
    }

    static Context restore(String traceParent) {
        return W3CTraceContextPropagator.getInstance().extract(Context.root(), traceParent, new TextMapGetter<>() {
            @Override
            public Iterable<String> keys(String carrier) {
                return List.of(TRACE_PARENT);
            }

            @Override
            public String get(String carrier, String key) {
                return TRACE_PARENT.equals(key) ? carrier : null;
            }
        });
    }
}
