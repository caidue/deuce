# Load benchmark

A [Gatling](https://gatling.io) simulation that books doubles at a steady rate with one saga variant and measures each
booking end to end (request, then polling until the saga ended). It needs the compose stack and the services running
(see the main README). Every booking gets four fresh members and a slot of its own; all payments go through.

```bash
./mvnw -pl load gatling:test -Dsaga=parallel -Drate=2 -Dseconds=30
```

The HTML report lands in `load/target/gatling/`. The group "saga end to end" is the number that compares the variants;
"confirmed" fails when a booking did not end CONFIRMED (Horror Story under load).

## Rush hour

`RushHourSimulation` (ADR 0014): 50 groups of four want the four courts of one Sunday 10:00 slot at the same moment,
through the gateway (port 8080). Each group tries the courts twice round until a hold works. It writes
`target/load-results/rush-hour-<saga>.json`: attempts, sagas started, winners confirmed, 409s, 429s, errors, and the
time until everyone had an answer.

```bash
./mvnw -pl load gatling:test -Dsimulation=RushHourSimulation -Dsaga=anthology -Dgroups=50
```
