# Load benchmark

A [Gatling](https://gatling.io) simulation that books doubles at a steady rate with one saga variant and measures each
booking end to end (request, then polling until the saga ended). It needs the compose stack and the services running
(see the main README). Every booking gets four fresh members and a slot of its own; all payments go through.

```bash
./mvnw -pl load gatling:test -Dsaga=parallel -Drate=2 -Dseconds=30
```

The HTML report lands in `load/target/gatling/`. The group "saga end to end" is the number that compares the variants;
"confirmed" fails when a booking did not end CONFIRMED (Horror Story under load).
