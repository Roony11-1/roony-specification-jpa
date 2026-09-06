# roony-specification-jpa

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)
![Java](https://img.shields.io/badge/Java-21%2B-blue)

Adaptador JPA de **`roony-specification-core`**. Expone `JpaPredicateBuilder<T>`, que convierte `FilterConditions` en un `Predicate` de Criteria API (`jakarta.persistence`), sin dependencias de Spring.

## Arquitectura

```text
HTTP/query params
       ↓
roony-specification-query-params → QueryParamsFilterParser (Map<String,String> → FilterConditions) [módulo separado]
       ↓
roony-specification-core         → FilterCondition, FilterConditions, FilterOperator, FilterParser, FilterException, ValueConverter
       ↓
roony-specification-jpa          → JpaPredicateBuilder (FilterConditions → Predicate) ← ESTE MÓDULO
       ↓
roony-specification-spring       → FilterSpecificationBuilder (FilterConditions → Specification<T>)
```

## Instalación

```xml
<dependency>
    <groupId>io.github.roony11-1</groupId>
    <artifactId>roony-specification-jpa</artifactId>
    <version>1.0.0</version>
</dependency>
```

> `jakarta.persistence-api` llega de forma transitiva. `roony-specification-spring` se apoya en este módulo, pero este módulo es usable con JPA puro sin Spring.

## Uso

```java
FilterConditions conditions = new FilterConditions()
        .add(new FilterCondition("precio", FilterOperator.GTE, "100"))
        .add(new FilterCondition("estado", FilterOperator.EQ, "ACTIVO"));

Predicate predicate = new JpaPredicateBuilder(conditions)
        .toPredicate(root, query, cb);

// con JPA puro: query.where(predicate)
// con Spring Data JPA: repository.findAll(specification) vía roony-specification-spring
```

El `CriteriaBuilder` (`cb`) y el `Root` (`root`) los provee la Criteria API (tu proveedor JPA o el call-site).

## API

```java
new JpaPredicateBuilder()                                   // sin condiciones
new JpaPredicateBuilder(FilterConditions)
new JpaPredicateBuilder(List<FilterCondition>)

.withCondition(FilterCondition)                             // agrega una condición
.withConditions(List<FilterCondition>)                      // agrega varias condiciones

.toPredicate(Root<?> root, CriteriaQuery<?> query, CriteriaBuilder cb)  // → Predicate
```

Con `FilterConditions` vacías devuelve `cb.conjunction()`. Los métodos `with*` son acumulativos.

## Operadores soportados

| Operador | Predicado |
|---|---|
| `EQ` | `campo = valor` |
| `NE` | `campo <> valor` |
| `GT` / `GTE` / `LT` / `LTE` | comparaciones |
| `IN` | `campo IN (…)` |
| `BETWEEN` | `campo BETWEEN a AND b` |
| `LIKE` | `campo LIKE '%valor%'` |
| `ILIKE` | `campo UPPER LIKE '%VALOR%'` (case-insensitive) |
| `IS_NULL` / `IS_NOT_NULL` | `campo IS [NOT] NULL` |

## Conversión de tipos y campos anidados

- Los valores string se convierten al tipo Java de la columna vía `ValueConverter` (`path.getJavaType()`): primitivos/wrappers, enums, `LocalDate`/`LocalDateTime`/`Instant`/`OffsetDateTime`, `UUID`, `String`.
- Soporta rutas con puntos para relaciones: `sucursal.nombre → root.get("sucursal").get("nombre")`.

## Errores

`FilterException` (un `RuntimeException`) se propaga tal cual ante operadores no soportados o valores mal tipados.

## Dependencias

- `roony-specification-core` (filtros, sintaxis y `ValueConverter`)
- `jakarta.persistence-api` (compile)

---

MIT License · [Roony11-1](https://github.com/roony11-1)