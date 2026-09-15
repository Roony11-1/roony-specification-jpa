# roony-specification-jpa

Adaptador JPA para [`roony-specification-core`](https://github.com/Roony11-1/roony-specification-core), encargado de transformar `FilterConditions` en predicados mediante Jakarta Criteria API.

Este módulo proporciona la implementación de persistencia de las condiciones de filtrado sin depender de Spring Data ni de ningún framework web.

## ¿Qué problema resuelve?

`roony-specification-core` define la estructura y semántica de los filtros, pero no conoce cómo estos filtros serán ejecutados contra una fuente de datos.

`roony-specification-jpa` actúa como adaptador entre ese modelo y Jakarta Persistence:

```text
FilterConditions
       │
       ▼
roony-specification-jpa
       │
       ▼
Jakarta Criteria API
       │
       ▼
Criteria Predicate
```

De esta forma, la definición de los filtros permanece desacoplada de JPA.

## Características

* Conversión de `FilterConditions` a `Predicate`.
* Construcción mediante Jakarta Criteria API.
* Soporte para propiedades anidadas.
* Conversión de valores según el tipo de la propiedad.
* Soporte para los operadores definidos por `roony-specification-core`.
* Sin dependencia de Spring.
* API orientada a composición y reutilización.

## Instalación

### Maven

```xml
<dependency>
    <groupId>io.github.roony11-1</groupId>
    <artifactId>roony-specification-jpa</artifactId>
    <version>1.0.0</version>
</dependency>
```

El módulo requiere una implementación de Jakarta Persistence proporcionada por la aplicación que lo utilice.

## Uso

Supongamos una entidad:

```java
@Entity
public class Product
{
    @Id
    private Long id;

    private String name;

    private BigDecimal price;
}
```

A partir de las condiciones definidas mediante `roony-specification-core`:

```java
FilterConditions conditions = ...;
```

el adaptador JPA permite convertirlas en un `Predicate` utilizando el contexto de Criteria API:

```java
CriteriaBuilder criteriaBuilder = entityManager.getCriteriaBuilder();

CriteriaQuery<Product> query =
        criteriaBuilder.createQuery(Product.class);

Root<Product> root = query.from(Product.class);

Predicate predicate =
        specificationBuilder.build(
                conditions,
                root,
                criteriaBuilder
        );

query.where(predicate);
```

El resultado puede utilizarse directamente dentro de una consulta Criteria.

## Construcción programática

El módulo también puede utilizarse sin ningún componente de Spring:

```text
Application
    │
    ├── roony-specification-core
    │       └── FilterConditions
    │
    └── roony-specification-jpa
            └── Criteria Predicate
                    │
                    ▼
              EntityManager
```

Esto permite utilizar el sistema de especificaciones directamente con Jakarta Persistence.

## Propiedades anidadas

Las condiciones pueden representar propiedades pertenecientes a relaciones o estructuras anidadas.

Por ejemplo:

```text
customer.address.city
```

puede resolverse mediante los paths correspondientes de Criteria API.

Esto permite mantener la definición del filtro independiente de la forma en que posteriormente se construye la consulta.

## Operadores

Los operadores disponibles son definidos por `roony-specification-core`.

Entre ellos se encuentran:

| Operador      | Descripción                 |
| ------------- | --------------------------- |
| `EQ`          | Igualdad                    |
| `NE`          | Diferente                   |
| `GT`          | Mayor que                   |
| `GTE`         | Mayor o igual               |
| `LT`          | Menor que                   |
| `LTE`         | Menor o igual               |
| `IN`          | Pertenencia a una colección |
| `LIKE`        | Coincidencia de texto       |
| `IS_NULL`     | Valor nulo                  |
| `IS_NOT_NULL` | Valor no nulo               |

La implementación JPA traduce estos operadores a las operaciones correspondientes de Criteria API.

## Conversión de tipos

Los valores utilizados en las condiciones pueden requerir conversión antes de ser utilizados en una expresión Criteria.

El módulo se encarga de realizar las conversiones necesarias de acuerdo con el tipo de la propiedad consultada.

Por ejemplo:

```text
"25"  →  Integer
"19.99" → BigDecimal
"2026-01-01" → LocalDate
```

Esto permite recibir condiciones representadas como valores externos sin trasladar esta responsabilidad a cada consumidor del adaptador.

## Arquitectura

La separación entre `core` y `jpa` permite mantener las responsabilidades aisladas:

```text
roony-specification-core
        │
        │ FilterConditions
        ▼
roony-specification-jpa
        │
        │ Criteria API
        ▼
Jakarta Persistence
```

`roony-specification-core` define **qué se quiere filtrar**, mientras que `roony-specification-jpa` define **cómo representar ese filtro utilizando JPA**.

El módulo no contiene lógica específica de Spring, HTTP ni query parameters.

## Dependencias

La arquitectura de la librería mantiene las responsabilidades separadas:

```text
roony-specification-core
        ▲
        │
roony-specification-jpa
        ▲
        │
roony-specification-spring
```

Esto permite utilizar `roony-specification-jpa` directamente con Jakarta Persistence o incorporarlo posteriormente mediante una integración como `roony-specification-spring`.

## Proyecto relacionado

* [`roony-specification-core`](https://github.com/Roony11-1/roony-specification-core) — Modelo y semántica de las condiciones de filtrado.
* [`roony-specification-query-params`](https://github.com/Roony11-1/roony-specification-query-params) — Conversión de parámetros HTTP a condiciones de filtrado.
* [`roony-specification-spring`](https://github.com/Roony11-1/roony-specification-spring) — Integración con Spring Data JPA mediante `Specification`.

## Versionado

El proyecto sigue versionado semántico mediante versiones publicadas en Maven Central.

La versión actual es:

```text
1.0.0
```

## Licencia

Este proyecto está disponible bajo la licencia MIT.