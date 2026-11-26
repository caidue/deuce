# The eight sagas

One flow, the doubles split payment (`context/domain/doubles-split-payment.md`), as all eight saga variants of *Software Architecture: The Hard Parts* (ADR 0010, ADR 0012). Measurements: the lab on the compose stack, median of three runs per scenario (README, "The eight sagas, measured"); load: see the README table and `load/`.

| Saga | Communication | Consistency | Coordination |
|---|---|---|---|
| [Epic](epic.md) | sync | atomic | orchestrated |
| [Phone Tag](phone-tag.md) | sync | atomic | choreographed |
| [Fairy Tale](fairy-tale.md) | sync | eventual | orchestrated |
| [Time Travel](time-travel.md) | sync | eventual | choreographed |
| [Fantasy Fiction](fantasy-fiction.md) | async | atomic | orchestrated |
| [Horror Story](horror-story.md) | async | atomic | choreographed |
| [Parallel](parallel.md) | async | eventual | orchestrated |
| [Anthology](anthology.md) | async | eventual | choreographed |
