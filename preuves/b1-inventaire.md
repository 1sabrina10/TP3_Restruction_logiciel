# B1 - Inventaire des spans de l'agent (trace 483ce2d929c604006b18ee3d45500eff, 33 spans, 2 services)

| Famille | Exemple | otel.scope.name | Operation |
|---|---|---|---|
| Conteneur web | POST /locations/{reference}/restitution | io.opentelemetry.tomcat-10.0 | requete HTTP entrante |
| Client HTTP | POST (localhost:8081) | io.opentelemetry.java-http-client | appel sortant vers parc |
| Spring Data | LocationJpa.findById | io.opentelemetry.spring-data-1.8 | methodes des depots |
| Hibernate | Session.find ...LocationEntite | io.opentelemetry.hibernate-6.0 | sessions ORM |
| JDBC | SELECT locations.location | io.opentelemetry.jdbc | requetes SQL |

Agent : 2.32.0. JVM reelle : Java 25.
Ce que l'agent ne dit pas : le mot "location", le montant, la cause metier d'un refus, le contenu de l'attente fixe.
