/**
 * TOUTE la configuration OpenTelemetry du navigateur est ici, et seulement ici.
 * L'instrumentation cliente du navigateur est expérimentale : on l'isole.
 */
import { context, ROOT_CONTEXT, SpanStatusCode, trace } from '@opentelemetry/api';
import { registerInstrumentations } from '@opentelemetry/instrumentation';
import { FetchInstrumentation } from '@opentelemetry/instrumentation-fetch';
import { OTLPTraceExporter } from '@opentelemetry/exporter-trace-otlp-http';
import { BatchSpanProcessor, WebTracerProvider } from '@opentelemetry/sdk-trace-web';
import { ZoneContextManager } from '@opentelemetry/context-zone';
import { Resource } from '@opentelemetry/resources';

const NOM_SERVICE = 'velos-frontend';
const URL_COLLECTOR = 'http://localhost:4318/v1/traces';
const DORSAL = /^http:\/\/localhost:8080\//;

export function demarrerTelemetrie(): void {
    // @ts-ignore
    const fournisseur = new WebTracerProvider({
        resource: new Resource({
            'service.name': NOM_SERVICE,
            'service.version': '1.0.0',
        }),
        spanProcessors: [
            new BatchSpanProcessor(
                new OTLPTraceExporter({ url: URL_COLLECTOR })
            ),
        ],
    });

    fournisseur.register({
        contextManager: new ZoneContextManager(),
    });

    registerInstrumentations({
        instrumentations: [
            new FetchInstrumentation({
                propagateTraceHeaderCorsUrls: [DORSAL],
                ignoreUrls: [/localhost:4318/],
            }),
        ],
    });
}

/** Un geste de l'utilisateur = une trace, dont le span racine est ce geste. */
export interface GesteTrace {
    readonly traceId: string;

    /** Exécute travail dans le contexte du geste, pour que les requêtes en soient les enfants. */
    executer<T>(travail: () => T): T;

    terminer(echec: boolean): void;
}

export function ouvrirGeste(nom: string): GesteTrace {
    const span = trace.getTracer(NOM_SERVICE).startSpan(
        nom,
        {},
        ROOT_CONTEXT
    );

    const contexte = trace.setSpan(ROOT_CONTEXT, span);

    return {
        traceId: span.spanContext().traceId,

        executer: (travail) => context.with(contexte, travail),

        terminer: (echec) => {
            if (echec) {
                span.setStatus({ code: SpanStatusCode.ERROR });
            }

            span.setAttribute('geste.issue', echec ? 'echec' : 'succes');
            span.end();
        },
    };
}
