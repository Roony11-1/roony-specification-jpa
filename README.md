# roony-specification-jpa

Adaptador JPA para [`roony-specification-core`](https://github.com/Roony11-1/roony-specification-core), encargado de transformar `FilterConditions` y `FilterExpression` en predicados mediante Jakarta Criteria API.

Este módulo proporciona la implementación de persistencia de las condiciones de filtrado sin depender de Spring Data ni de ningún framework web.

```text
FilterConditions / FilterExpression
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

El módulo no depende de Spring y está diseñado para consumirse directamente con cualquier implementación de Jakarta Persistence.

## ¿Qué problema resuelve?

`roony-specification-core` define la estructura y semántica de los filtros, pero no conoce cómo estos filtros serán ejecutados contra una fuente de datos.

`roony-specification-jpa` actúa como adaptador entre ese modelo y Jakarta Persistence, traduciendo condiciones y expresiones booleanas a `Predicate` de Criteria API.

```text
Entrada externa
       │
       ▼
Condiciones de filtrado (core)
       │
       ▼
roony-specification-jpa
       │
       ▼
Criteria Predicate
       │
       ▼
JPA / Hibernate
```

## Características

- Conversión de `FilterConditions` (AND plano) y `FilterExpression` (AND + OR + NOT) a `Predicate`.
- Construcción mediante Jakarta Criteria API.
- Soporte para los operadores definidos por `roony-specification-core`: `EQ`, `NE`, `LIKE`, `ILIKE`, `GT`, `GTE`, `LT`, `LTE`, `IN`, `BETWEEN`, `IS_NULL`, `IS_NOT_NULL`.
- Soporte para propiedades anidadas (`a.b.c`); `a.b` implica join aguas abajo en JPA.
- Conversión de valores según el tipo de la propiedad mediante `IValueConverter`.
- **Semántica SQL 3VL** (three-valued logic), no 2VL.
- `PathResolver` inyectable para resolver paths con estrategias propias.
- `IValueConverter` inyectable para conversión de valores.
- Interoperable con la allowlist de campos filtrables de core (`@Filterable`, `FilterableModel`, `FilterableFields`, `FilterableFilterParser`); ver [Campos filtrables (allowlist)](#campos-filtrables-allowlist).
- Errores clasificados mediante `FilterException` + `FilterErrorCode`.
- Sin dependencia de Spring ni de ningún framework web/HTTP.
- No contiene lógica específica de query parameters; la entrada HTTP se interpreta en `roony-specification-query-params`.

## Instalación

### Maven

```xml
<dependency>
    <groupId>io.github.roony11-1</groupId>
    <artifactId>roony-specification-jpa</artifactId>
    <version>2.5.0</version>
</dependency>
```

Requiere **Java 21**. Esta versión requiere `roony-specification-core` **2.4.0**.

El módulo requiere una implementación de Jakarta Persistence proporcionada por la aplicación que lo utilice (Hibernate, EclipseLink, etc.).

### Versiones

| Componente | Versión |
| --- | --- |
| `roony-specification-jpa` | **2.5.0** |
| `roony-specification-core` | **2.4.0** |
| Jakarta Persistence API | **3.2.0** |
| Java | **21** |
| Spring Boot | **4.x** (compatible; este módulo **no** declara dependencias Spring) |

`jakarta.persistence-api` **3.2.0** corresponde a **Jakarta EE 11**, que es la base de **Spring Boot 4**. En una aplicación Spring Boot 4 **no** hace falta fijar la versión: el BOM la gestiona. Si este módulo se usa fuera de Spring Boot, declara `jakarta.persistence-api` **3.2.0** explícitamente.

> Si `2.5.0` todavía no está publicada en Maven Central, puede instalarse localmente desde el repositorio:
>
> ```powershell
> git clone https://github.com/Roony11-1/roony-specification-jpa.git
> cd roony-specification-jpa
> mvn clean install "-Dgpg.skip=true"
> ```
>
> (requiere tener `roony-specification-core` **2.4.0** instalado primero, p. ej. `mvn clean install "-Dgpg.skip=true"` en `roony-specification-core`, o añadirlo explícitamente con `<version>2.4.0</version>`).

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

    private LocalDate releaseDate;

    @ManyToOne
    private Brand brand;
}
```

A partir de las condiciones definidas mediante `roony-specification-core`:

```java
FilterConditions conditions = new FilterConditions();
conditions.add(new FilterCondition("name", FilterOperator.LIKE, "phone"));
conditions.add(new FilterCondition("price", FilterOperator.GTE, "100"));
```

el adaptador JPA permite convertirlas en un `Predicate`:

```java
CriteriaBuilder cb = entityManager.getCriteriaBuilder();
CriteriaQuery<Product> query = cb.createQuery(Product.class);
Root<Product> root = query.from(Product.class);

JpaPredicateBuilder builder = new JpaPredicateBuilder(conditions);

Predicate predicate = builder.toPredicate(root, query, cb);
query.where(predicate);

List<Product> results = entityManager.createQuery(query).getResultList();
```

También pueden construirse condiciones directamente sin parser (`new FilterCondition("precio", FilterOperator.GTE, "100")`, `FilterConditions.of(...)`, `new FilterConditions(lista)`); ver la sección **Construcción manual** del README de `roony-specification-core`. El adaptador no depende de `IFilterParser`: recibe `FilterConditions` / `FilterExpression` ya construidas.

## API pública

### `JpaPredicateBuilder`

Clase `io.github.roony11_1.specification.jpa.JpaPredicateBuilder`. **Final**; acumula condiciones y expresiones, y produce un `Predicate` de Criteria API. **No es thread-safe**: construir uno por consulta.

#### Constructores

| Constructor | Notas |
| --- | --- |
| `JpaPredicateBuilder()` | Sin condiciones. Equivale a `cb.conjunction()` al invocar `toPredicate`. Converter → `DefaultValueConverter`; resolver → `DotPathResolver`. |
| `JpaPredicateBuilder(FilterConditions conditions)` | `null` se interpreta como condiciones vacías. |
| `JpaPredicateBuilder(List<FilterCondition> conditions)` | `null` se interpreta como condiciones vacías (core 2.0.0 `FilterConditions(List)` tolera `null`); los **elementos** `null` se rechazan (`NullPointerException`). |
| `JpaPredicateBuilder(IValueConverter converter)` | Conversor custom. `null` → `DefaultValueConverter`. |
| `JpaPredicateBuilder(IValueConverter converter, PathResolver pathResolver)` | Ambos custom. `null` → defaults. |
| `JpaPredicateBuilder(Class<?> entityType)` | Activa la allowlist del modelo (política `@FilterMode` o `STRICT` por defecto). |
| `JpaPredicateBuilder(FilterConditions conditions, Class<?> entityType)` | Condiciones iniciales + allowlist del modelo. |
| `JpaPredicateBuilder(List<FilterCondition> conditions, Class<?> entityType)` | Lista inicial + allowlist del modelo. |
| `JpaPredicateBuilder(Class<?> entityType, IValueConverter converter)` / `JpaPredicateBuilder(Class<?> entityType, IValueConverter converter, PathResolver pathResolver)` | Allowlist del modelo + converter/resolver custom. |

> **Nota:** `new JpaPredicateBuilder(null)` es ambiguo entre `FilterConditions`, `List<FilterCondition>` e `IValueConverter`. Castea el argumento (`(FilterConditions) null`, `(List<FilterCondition>) null`, `(IValueConverter) null`) o usa el constructor sin args.

#### Mutadores

```java
JpaPredicateBuilder withCondition(FilterCondition condition);
JpaPredicateBuilder withConditions(List<FilterCondition> conditions);
JpaPredicateBuilder withExpression(FilterExpression expression);
JpaPredicateBuilder withFilterable(FilterableFields fields);
JpaPredicateBuilder policy(FilterPolicy policy); // override puntual de la política
@Deprecated(forRemoval = true) JpaPredicateBuilder withFilterable(Class<?> entityType); // usar constructor
@Deprecated(forRemoval = true) JpaPredicateBuilder withFilterable(Class<?> entityType, FilterableModel model); // usar constructor
// Capa de alto nivel (delegan en FilterCondition.where(...)):
JpaPredicateBuilder equalTo(String field, Object value);
JpaPredicateBuilder notEqualTo(String field, Object value);
JpaPredicateBuilder greaterThan(String field, Object value);
JpaPredicateBuilder greaterThanOrEqualTo(String field, Object value);
JpaPredicateBuilder lessThan(String field, Object value);
JpaPredicateBuilder lessThanOrEqualTo(String field, Object value);
JpaPredicateBuilder between(String field, Object min, Object max);
JpaPredicateBuilder in(String field, Collection<?> values);
JpaPredicateBuilder in(String field, Object... values);
JpaPredicateBuilder isNull(String field);
JpaPredicateBuilder isNotNull(String field);
JpaPredicateBuilder like(String field, Object value);
JpaPredicateBuilder iLike(String field, Object value);
```

- Todos son **fluent** (`return this`).
- La clase de entidad se pasa **directa al constructor** (`new JpaPredicateBuilder(Producto.class)`), lo que activa la allowlist automáticamente; `policy(FilterPolicy)` es el override puntual (precedencia: override del builder > `@FilterMode` del modelo > default `STRICT`).
- `withFilterable(Class<?>)` y `withFilterable(Class<?>, FilterableModel)` se heredan de `AbstractFilterBuilder` (core 2.4.0), están **deprecados** (`@Deprecated(forRemoval = true)`) y siguen funcionando igual durante la 2.x; `withFilterable(null)` solo como `(FilterableFields) null` limpia la allowlist.
- La capa de alto nivel agrega condiciones directamente al builder sin construir `FilterCondition` a mano; `withCondition(...)` sigue disponible.
- Condicionales de alto nivel: `withWhen(valor, (b, valor) -> ...)` (omite `null` y `String` en blanco), `withWhen(valor, predicado, (b, valor) -> ...)`, `withWhen(boolean, b -> ...)` y las variantes clásicas con `FilterCondition`.
- `withCondition(null)` → `NullPointerException` (core rechaza condiciones nulas).
- `withConditions` añade todos los elementos al final; `null` como lista no hace nada; elementos `null` rechazados; `withConditions` **no** reemplaza lo acumulado.
- `withExpression(expr)` fija una expresión adicional; `withExpression(null)` la limpia. No sustituye `FilterConditions`; se **combinan con AND** (ver tabla siguiente).

#### `toPredicate`

```java
Predicate toPredicate(Root<?> root, CriteriaQuery<?> query, CriteriaBuilder cb);
Predicate toPredicate(Root<?> root, CriteriaQuery<?> query, CriteriaBuilder cb,
                      FilterExpression expression);
```

- `root` no null; `cb` no null; `query` se acepta por contrato Criteria pero **no se usa** hoy.
- Devuelve `Predicate`, nunca `null`. No se evalúa en Java: siempre se construye la expresión Criteria.
- La segunda forma **aditiva** evalúa **solo** `expression`, **ignorando** `withCondition` / `withConditions` / `withExpression`. `null` → `cb.conjunction()`. Para combinar, hazlo explícitamente con `FilterExpression.and(...)`.
- Ningún método de `JpaPredicateBuilder` se ha eliminado ni renombrado en 2.0.0 (ver [Migración](#migración-100--200)).

Semántica de la forma de 3 argumentos (`toPredicate(root, query, cb)`):

| Situación | Resultado |
| --- | --- |
| `FilterConditions` vacío, sin `expression` | `cb.conjunction()` |
| `FilterConditions` no vacío | `cb.and(conditions...)` |
| `FilterConditions` no vacío + `withExpression(expr)` | `cb.and(conditions.toExpression(), expr)` (`AND(conditions, expression)`) |
| `FilterConditions` vacío + `withExpression(expr)` | `expr` |
| `withExpression(null)` | se trata como sin `expression` |
| `FilterConditions` vacío + sin `expression` | `cb.conjunction()` (`FilterExpression.And` vacío → verdadero) |

### `PathResolver`

Interfaz `io.github.roony11_1.specification.jpa.PathResolver`. Resuelve un identificador con puntos (`"brand.name"`) a un `Path` de Criteria.

```java
public interface PathResolver
{
    Path<?> resolve(Path<?> root, String field);

    static PathResolver defaultResolver() { ... }
}
```

- Por defecto, `DotPathResolver` (`io.github.roony11_1.specification.jpa.internal`) navega `root.get("brand").get("name")`; `field.split("\\.")`.
- **Contrato:** si el campo no puede resolverse (`null`, en blanco, segmento desconocido), la implementación **debe** lanzar `FilterException` con `FilterErrorCode.INVALID_FIELD`. El walker **no** traduce excepciones del resolver: confía en este contrato. Un `PathResolver` custom es responsable de cumplirlo.
- Inyectable con `new JpaPredicateBuilder(converter, pathResolver)` (`null` → default).

Ejemplo de resolver custom (snake_case → camelCase):

```java
PathResolver snakeCase = (root, field) ->
{
    String camel = Arrays.stream(field.split("\\."))
            .map(MyExample::toCamelCase)
            .collect(Collectors.joining("."));
    return PathResolver.defaultResolver().resolve(root, camel);
};

JpaPredicateBuilder builder = new JpaPredicateBuilder(null, snakeCase);
```

### `IValueConverter`

Interfaz de core `io.github.roony11_1.specification.core.converter.IValueConverter` que traduce valores externos al tipo de la propiedad.

```java
Object convert(Class<?> targetType, String value);
List<Object> convertList(Class<?> targetType, String value);
```

- Por defecto, `io.github.roony11_1.specification.core.converter.DefaultValueConverter` (ver [Conversión de tipos](#conversión-de-tipos)).
- El adaptador convierte `value` / `value2` / listas llamando `convert(javaType, raw.toString())`; los valores `LIKE`/`ILIKE` se usan como texto tal cual.
- Inyectable con `new JpaPredicateBuilder(converter)` o `new JpaPredicateBuilder(converter, pathResolver)` (`null` → `DefaultValueConverter` / `DotPathResolver`).

Ejemplo de conversor custom (por ejemplo, normalizador de códigos):

```java
IValueConverter custom = new IValueConverter()
{
    private final IValueConverter delegate = new DefaultValueConverter();

    @Override
    public Object convert(Class<?> targetType, String value)
    {
        return delegate.convert(targetType, value == null ? null : value.trim().toUpperCase());
    }

    @Override
    public List<Object> convertList(Class<?> targetType, String value)
    {
        return delegate.convertList(targetType, value);
    }
};

JpaPredicateBuilder builder = new JpaPredicateBuilder(custom);
```

---

## Operadores

Los operadores disponibles son los de `roony-specification-core` (`FilterOperator`, 12 en total; los tokens se resuelven case-insensitive y `neq`→`NE`, `equals`→`EQ` en `FilterOperator.fromToken`; la aridad la valida `FilterCondition`). Este adaptador los traduce a Criteria API:

| Operador | Descripción | Valores | Traducción Criteria API |
| --- | --- | --- | --- |
| `EQ` | Igualdad | 1 | `cb.equal(path, value)` |
| `NE` | Diferente (**no incluye `NULL`**; ver 3VL) | 1 | `cb.notEqual(path, value)` |
| `LIKE` | Coincidencia de texto (`%...%` automático; sin escape de `%`/`_`) | 1 | `cb.like(path.as(String.class), "%" + raw + "%")` |
| `ILIKE` | Igual que `LIKE`, case-insensitive | 1 | `cb.like(cb.lower(path.as(String.class)), "%" + raw.toString().toLowerCase() + "%")` |
| `GT` | Mayor que | 1 | `cb.greaterThan(path.as(Comparable.class), value)` |
| `GTE` | Mayor o igual | 1 | `cb.greaterThanOrEqualTo(...)` |
| `LT` | Menor que | 1 | `cb.lessThan(...)` |
| `LTE` | Menor o igual | 1 | `cb.lessThanOrEqualTo(...)` |
| `IN` | Pertenencia a colección | 1 (lista separada por comas; elementos vacíos rechazados) | `path.in(converter.convertList(javaType, raw.toString()))` |
| `BETWEEN` | Rango inclusivo `[value, value2]` | 2 | `cb.between(path.as(Comparable.class), low, high)` |
| `IS_NULL` | Valor nulo | 0 | `cb.isNull(path)` |
| `IS_NOT_NULL` | Valor no nulo | 0 | `cb.isNotNull(path)` |

Notas:

- `FilterCondition` (core) valida la **aridad** al construirse: `MISSING_VALUE` si falta un valor (también cadena en blanco), `INVALID_ARITY` si sobra, `INVALID_FIELD` si el campo es nulo/en blanco. Los unarios `IS_NULL`/`IS_NOT_NULL` no llevan valor. `INVALID_COLLECTION` / `INVALID_VALUE` aparecen aguas abajo en la conversión de `IN`.
- Valor no convertible al tipo de la propiedad → `FilterException` `INVALID_VALUE`; tipo de propiedad no soportado por el converter → `UNSUPPORTED_TYPE`; `MISSING_VALUE` si el operador requiere valor; errores inesperados de Criteria se envuelven en `FilterException` `INVALID_VALUE` (los `FilterException` se repropagan tal cual).
- `LIKE`/`ILIKE` operan sobre `path.as(String.class)`; un `%`/`_` dentro del valor no se escapa.
- `BETWEEN` es inclusivo en ambos extremos; ambos extremos se convierten al tipo de la propiedad; `Comparable` requerido.

Ejemplo de `BETWEEN`:

```java
new FilterCondition("releaseDate", FilterOperator.BETWEEN, "2026-01-01", "2026-12-31");
```

Ejemplo de `ILIKE`:

```java
new FilterCondition("name", FilterOperator.ILIKE, "PHONE");
// WHERE LOWER(name) LIKE '%phone%'
```

Ejemplo de `IN`:

```java
new FilterCondition("id", FilterOperator.IN, "1,2,3,4");
// WHERE id IN (1, 2, 3, 4)
```

---

## Combinación lógica: AND, OR, NOT

Una `FilterCondition` individual es una proposición sobre un campo. Varias condiciones se combinan con lógica booleana. JPA consume dos formas aditivas de `roony-specification-core`, **no excluyentes**. **Sin XOR** (ver [No hay XOR](#no-hay-xor)).

### `FilterConditions` = AND

`FilterConditions` es una lista plana y **siempre** se combina con **AND**.

```java
FilterConditions conditions = new FilterConditions();
conditions.add(new FilterCondition("name", FilterOperator.LIKE, "phone"));
conditions.add(new FilterCondition("price", FilterOperator.GTE, "100"));

Predicate p = new JpaPredicateBuilder(conditions).toPredicate(root, query, cb);
// WHERE name LIKE '%phone%' AND price >= 100
```

- Vacío → `cb.conjunction()`.
- `null` en el constructor → condiciones vacías.
- Condición individual `null` → rechazada por core (`NullPointerException`).
- `conditions.toExpression()` convierte el AND plano en `FilterExpression.And`; lista vacía → `And` vacío → `cb.conjunction()`.

### `FilterExpression`: AND + OR + NOT

`io.github.roony11_1.specification.core.filter.FilterExpression` es un árbol **inmutable**, tipo `sealed`, con `Condition`, `And`, `Or`, `Not`. Con AND + OR + NOT se pueden construir **proposiciones** (lógica proposicional completa).

```java
FilterExpression expr = FilterExpression.and(
        FilterExpression.condition(
                new FilterCondition("name", FilterOperator.LIKE, "phone")),
        FilterExpression.or(
                FilterExpression.condition(
                        new FilterCondition("price", FilterOperator.LT, "50")),
                FilterExpression.condition(
                        new FilterCondition("price", FilterOperator.GT, "1000"))),
        FilterExpression.not(
                FilterExpression.condition(
                        new FilterCondition("brand.name", FilterOperator.EQ, "ACME")))
);

Predicate p = new JpaPredicateBuilder().toPredicate(root, query, cb, expr);
// WHERE name LIKE '%phone%'
//   AND (price < 50 OR price > 1000)
//   AND NOT (brand.name = 'ACME')
```

**Construcción** (core; factories `condition(c)`/`of(c)`, `and(a, b, …)`/`and(lista)`, `or(a, b, …)`/`or(lista)`, `not(x)`):

| Forma | Predicado |
| --- | --- |
| `Condition` | hoja delegada a `OperatorDispatcher` |
| `And(...)` | `cb.and(children...)` |
| `And(...)` vacío | `cb.conjunction()` (verdadero) |
| `Or(...)` | `cb.or(children...)` |
| `Or(...)` vacío | `cb.disjunction()` (falso) |
| `Not(child)` | `cb.not(child)` |

- `FilterOperator` sigue siendo el operador **por campo**; los operadores lógicos no son `FilterOperator`.
- **Mapeo recursivo**; no se evalúa en Java; `Not(And)`, `Not(Or)`, doble negación, `Not` sobre `And`/`Or` vacíos se construyen tal cual.
- **Semántica SQL 3VL** del motor (alineada con `InMemoryFilter` de core); ver [Semántica SQL 3VL](#semántica-sql-3vl-importante).
- **`toPredicate(root, query, cb, expr)`** (forma aditiva de 4 argumentos) evalúa solo `expr`, ignorando lo acumulado; `null` → `cb.conjunction()`.
- La combinación lógica **no abre campos ni operadores**; la allowlist (core) se aplica por hoja; ver [Campos filtrables (allowlist)](#campos-filtrables-allowlist).

### `FilterConditions` + `FilterExpression`

```java
FilterExpression combined = FilterExpression.and(
        conditions.toExpression(),   // AND plano de FilterConditions
        FilterExpression.condition(
                new FilterCondition("id", FilterOperator.IS_NOT_NULL, null))
);
```

Con la forma de 3 argumentos, `withExpression(expr)` **se combina** con `FilterConditions` (`AND(conditions, expression)`); con la forma de 4 argumentos se ignora lo acumulado. Construye explícitamente con `FilterExpression.and(...)` si necesitas combinar desde la forma de 4 argumentos.

### No hay XOR

`XOR` no es primitivo; no se añade a `FilterOperator` ni a `FilterExpression`. `a XOR b` se escribe explícitamente:

```java
FilterExpression.or(
        FilterExpression.and(a, FilterExpression.not(b)),
        FilterExpression.and(FilterExpression.not(a), b));
```

---

## Semántica SQL 3VL (importante)

**Este módulo usa la semántica del motor SQL** (3VL), alineada con `InMemoryFilter` de core.

SQL tiene **tres valores**: `TRUE`, `FALSE`, `UNKNOWN`. `NULL` **no** es `FALSE`. `NULL = NULL` no es `TRUE`; es `UNKNOWN`. Una condición sobre un campo `NULL` suele producir `UNKNOWN`, no `FALSE`. El `WHERE` conserva **solo `TRUE`**; `FALSE` y `UNKNOWN` se descartan.

### Reglas `AND` / `OR` / `NOT`

```text
AND:  TRUE AND UNKNOWN = UNKNOWN        OR:   TRUE OR UNKNOWN  = TRUE        NOT: NOT TRUE   = FALSE
      FALSE AND UNKNOWN = FALSE                FALSE OR UNKNOWN = UNKNOWN          NOT FALSE  = TRUE
      UNKNOWN AND UNKNOWN = UNKNOWN            UNKNOWN OR UNKNOWN = UNKNOWN        NOT UNKNOWN = UNKNOWN
```

`cb.and`, `cb.or`, `cb.not` preservan 3VL de forma nativa; **no** se reescribe `NOT(EQ)` a `NE`, ni se convierte `UNKNOWN` a `FALSE`, ni se añade modo 2VL. `UNKNOWN` no es expresable como booleano Java; es resultado SQL. `FilterExpression.And[]` → `cb.conjunction()`; `FilterExpression.Or[]` → `cb.disjunction()`. `IS NULL` / `IS NOT NULL` son las formas explícitas para convertir presencia/ausencia de `NULL` en `TRUE`/`FALSE`. `NOT (nombre IS NULL)` ≡ `nombre IS NOT NULL`.

### Consecuencias prácticas

| Expresión | `valor = NULL` | ¿Pasa el `WHERE`? |
| --- | --- | --- |
| `nombre = 'Juan'` | `UNKNOWN` | **No** |
| `nombre <> 'Juan'` | `UNKNOWN` | **No** (¡no significa "distinto o nulo"!) |
| `NOT (nombre = 'Juan')` | `NOT UNKNOWN` → `UNKNOWN` | **No** |
| `nombre IS NULL` | `TRUE` | **Sí** |
| `nombre IS NOT NULL` | `FALSE` | No |
| `nombre = 'Juan' OR nombre IS NULL` | `TRUE` | **Sí** (incluye nulos explícitamente) |
| `nombre IS NOT NULL AND nombre <> 'Juan'` | `FALSE` | No (pero es lo que probablemente querías) |

La misma regla aplica a `GT`, `GTE`, `LT`, `LTE`, `BETWEEN`, `IN`, `LIKE`, `ILIKE` sobre campos `NULL`. `NE` no incluye `NULL`. `NOT(a = x OR a IS NULL)`, `nombre IS NOT NULL AND nombre <> 'Juan'`, etc. se escriben explícitamente.

### Advertencia clave: `NOT` **no** es `NE`

```java
// NO incluye filas con nombre NULL
FilterExpression.not(
        FilterExpression.condition(
                new FilterCondition("nombre", FilterOperator.EQ, "Juan")));

// TAMPOCO incluye filas con nombre NULL
FilterExpression.condition(
        new FilterCondition("nombre", FilterOperator.NE, "Juan"));
```

Ambas excluyen nulos. Si quieres "distinto de Juan **o** nulo", escríbelo explícitamente:

```java
FilterExpression.or(
        FilterExpression.condition(
                new FilterCondition("nombre", FilterOperator.NE, "Juan")),
        FilterExpression.condition(
                new FilterCondition("nombre", FilterOperator.IS_NULL, null)));
```

### Equivalencia con `InMemoryFilter`

**Alineada.** `InMemoryFilter` de core evalúa con la misma **3VL del motor SQL**: una condición sobre campo `null` es `UNKNOWN` salvo `IS_NULL`; `NOT UNKNOWN = UNKNOWN`; `AND[]=TRUE`, `OR[]=FALSE`, y solo se conserva `TRUE`. La misma `FilterExpression` selecciona las mismas filas en memoria que en base de datos (salvo diferencias propias de cada BD, p. ej. `LIKE`/`ILIKE`).

---

## Conversión de tipos

Los valores de `FilterCondition` viajan como `Object` (típicamente `String`, p. ej. desde query-params, o ya tipados desde código Java) y se convierten al **tipo de la propiedad** (`path.getJavaType()`) antes de construir la expresión Criteria, mediante `IValueConverter.convertValue` (escalar) y `convertList(Class, Object)` (`IN`: acepta texto `"1,2,3"`, una `Collection` o un array tipados). `null` o valor en blanco no es válido por aridad en `FilterCondition` (`MISSING_VALUE`); `DefaultValueConverter.convert` devuelve `null` para `null`/en blanco. `LIKE`/`ILIKE` usan el texto tal cual.

```text
"25"          →  Integer
"19.99"       →  BigDecimal
"true"        →  Boolean
"2026-01-01"  →  LocalDate
"uuid"        →  UUID
"ACTIVE"      →  enum OrderStatus
```

`DefaultValueConverter` por defecto cubre:

- numéricos `Integer`/`int`, `Long`/`long`, `Short`/`short`, `Byte`/`byte`, `Double`/`double`, `Float`/`float`, `BigDecimal`, `BigInteger`
- `Boolean` / `boolean`
- `enum`
- temporales ISO-8601: `LocalDate`, `LocalDateTime`, `LocalTime`, `Instant`, `OffsetDateTime`
- `UUID`
- `String` (también `Object`, sin conversión); valor `null`/en blanco → `null`

- `IN` se convierte con `convertList(javaType, raw.toString())`; lista separada por comas; elemento vacío → `INVALID_COLLECTION`; lista vacía → `MISSING_VALUE`; elemento no convertible → `INVALID_VALUE`.
- `BETWEEN` convierte `value` y `value2` por separado.
- Valor no convertible → `FilterException` `INVALID_VALUE`; tipo no soportado → `UNSUPPORTED_TYPE`.
- `DefaultValueConverter(List<IValueParser>)` permite registrar parsers propios (core).

Los conversores se inyectan con `JpaPredicateBuilder(IValueConverter)` o `JpaPredicateBuilder(IValueConverter, PathResolver)`. Ver la sección **Conversión de tipos** del README de `roony-specification-core`.

---

## Campos anidados

Los paths con puntos (`a.b.c`) se resuelven con `root.get("a").get("b").get("c")` (`DotPathResolver`).

```java
new FilterCondition("brand.name", FilterOperator.EQ, "ACME");
new FilterCondition("brand.address.city", FilterOperator.LIKE, "Madrid");
```

- **Campo inexistente** → `FilterException` con código `INVALID_FIELD`.
- `field = null` o en blanco → `INVALID_FIELD`.
- **Segmento desconocido** → `INVALID_FIELD` (el detalle indica el segmento).
- `a.b` implica **join** aguas abajo en JPA; no se valida contra una allowlist en este módulo (ortogonal; ver [Campos filtrables (allowlist)](#campos-filtrables-allowlist)).
- La lógica exacta es del `PathResolver`; un resolver custom debe cumplir el contrato `INVALID_FIELD`.

---

## Campos filtrables (allowlist)

La allowlist de campos filtrables vive en **`roony-specification-core`** (`io.github.roony11_1.specification.core.filter`), no en este adaptador. Es **opt-in** al pasar la clase de entidad al builder o una `FilterableFields` explícita; sin Spring ni nueva dependencia. **Default-deny / fail-closed (`STRICT`):** si el modelo no declara nada (ni anotación ni clase de config), **no es filtrable**; la política **`OPEN`** (opcional) permite todos los campos legibles salvo `@NotFilterable`. Al construir con `new JpaPredicateBuilder(Producto.class)` / `new JpaPredicateBuilder(conditions, Producto.class)`, `toPredicate(...)` valida la expresión efectiva contra la allowlist resuelta (`policy(...)` > `@FilterMode` > `STRICT`) antes de traducir a Criteria. Si no se pasa clase ni `withFilterable`, el builder no aplica allowlist (construye `Predicate` para campos existentes). **No es control de acceso BD.**

### `@FilterMode` y `@NotFilterable`

```java
@FilterMode(FilterPolicy.OPEN)   // por defecto STRICT en AbstractFilterBuilder
public class Producto
{
    String libre;                // filtrable en OPEN
    @NotFilterable String secreto;          // SIEMPRE rechazado (INVALID_FIELD)
    @Filterable @NotFilterable String ambos; // @NotFilterable gana SIEMPRE
}
```

`@NotFilterable` (`FIELD`/`METHOD`/`RECORD_COMPONENT`) gana en ambas políticas, incluso si el mismo miembro también lleva `@Filterable`; no se abre el campo ni su ruta nested. `policy(FilterPolicy)` en el builder es el override puntual y gana sobre `@FilterMode` del modelo y sobre el default `STRICT`.

### `@Filterable` (fuente primaria)

Anotación `io.github.roony11_1.specification.core.filter.Filterable`, `@Documented`, `RetentionPolicy.RUNTIME`, `@Target({ FIELD, METHOD, RECORD_COMPONENT })`. Sobre campos, getters `getX()`/`isX()` y componentes de record. **Un campo sin `@Filterable` no es filtrable.** Nombre mal escrito o desconocido ⇒ no filtrable (`INVALID_FIELD`); no abre campos inexistentes.

```java
@Filterable(operators = FilterOperator.EQ)      // solo EQ; vacío = todos los operadores
@Filterable(externalName = "precioMin")         // alias público -> interno; vacío = nombre del campo
@Filterable(nested = true)                      // permite a.b sobre el tipo anidado si b es filtrable
```

- `operators` vacío = todos los operadores (la **aplicabilidad al tipo** se sigue validando aguas abajo); unarios `IS_NULL`/`IS_NOT_NULL`, `BETWEEN` (dos valores), `IN` (lista) se permiten **a conciencia**; el check es sobre `FilterCondition.getOperator()` **normalizado**.
- `externalName` + `FilterableModel.aliases()` (external→internal) se unen; el check se hace **siempre sobre el nombre interno tras alias**; **un alias no abre un campo no declarado**; conflicto alias↔campo interno ⇒ falla cerrado.
- Escaneo por reflexión sin Spring: records; **herencia**; no requiere `public` (`setAccessible`); `@Filterable` en campo y getter del mismo nombre se fusiona; conflicto de `operators`/`externalName`/`nested` ⇒ falla cerrado. **`transient` no filtrable; `static` no filtrable; sintéticos ignorados; `@Filterable` en campo no legible ⇒ falla cerrado.** No confundir con **Hibernate `@Filter`/`@FilterDef`** (inyecta `WHERE`; no es seguridad; core no depende de Hibernate) ni con `@Transient` de JPA. **Spring `@Filterable` no existe.**

### `FilterableModel` (opcional; modelo presente ⇒ manda)

```java
public interface FilterableModel
{
    Set<String> filterableFields();                                              // nombres internos + rutas nested explícitas; vacío = nada
    default Set<FilterOperator> allowedOperators(String field) { return EnumSet.allOf(FilterOperator.class); } // no restringe extra
    default Map<String, String> aliases() { return Map.of(); }                   // external -> internal

    static FilterableModel none();                                               // nada filtrable
    static FilterableModel of(String... fields);                                 // allowlist simple
}
```

La entidad puede implementarlo, o pasarse explícitamente. Si hay modelo, **`filterableFields()` define el conjunto** (`@Filterable` se sigue escaneando pero **no amplía**); modelo explícito gana sobre el implementado; `none()`/vacío ⇒ nada. `allowedOperators(F)`: si no es "no restringir", **gana** sobre `@Filterable.operators`. Conjunto resultante **nunca amplía** lo permitido por la capa de persistencia.

### `FilterableFields`

```java
FilterableFields fields = FilterableFields.of(Product.class);                 // @Filterable scan; modelo implementado detectado
FilterableFields fields2 = FilterableFields.of(Product.class, model);         // explícito; null => solo anotaciones; gana sobre el implementado
```

Inmutable (`Objects.requireNonNull(entity)`). API:

| Método | Contrato |
| --- | --- |
| `isFilterable(String field)` | resuelve alias; nombre interno; **default-deny**; nested `a.b`; reservados no; conflictos no; tipo no resoluble no; protección contra ciclos |
| `allowedOperators(String field)` | operadores permitidos; vacío = nada permitido (campo no filtrable); conjunto completo = sin restricción; operadores del **campo hoja**; copia inmutable |
| `aliases()` | external→internal; unido; reservados excluidos; copia inmutable |
| `filterableFields()` | nombres internos + rutas nested explícitas; sin `page`/`size`/`sort`; copia inmutable |
| `validate(FilterCondition condition)` | `NullPointerException` si `null`; `INVALID_FIELD` si no filtrable; `INVALID_OPERATOR` si no permitido; resuelve alias; chequea nombre interno; no enumera la allowlist |
| `validateExpression(FilterExpression expression)` | recorre **todo el árbol** (`AND`/`OR`/`NOT`, agrupación, vacíos) y valida **cada hoja**; la combinación lógica no abre campos/operadores |
| `resolveAlias(String externalName)` | `null`⇒`null`; desconocido se devuelve igual; no abre no declarado; no aplica sobre reservados; alias en raíz + ruta nested |
| `nested(String field)` | `FilterableFields` del tipo anidado para `a.b`; vacío si no resoluble o reservado (falla cerrado) |
| `RESERVED_FIELDS` | `page`, `size`, `sort`; no son campos; no se anotan; no se listan; un alias no los reabre |
| `isModelPresent()` / `entityType()` | metadatos |

### `FilterableFilterParser` (`IFilterParser` + `entityType`)

`io.github.roony11_1.specification.core.filter.FilterableFilterParser implements IFilterParser`; **rechazo en core**, no en query-params ni Spring; **no reemplaza `DefaultFilterParser`**; `FilterErrorCode` reutilizado; mensajes estables "Campo no filtrable" / "Operador no permitido para el campo"; **no enumerar la allowlist**.

```java
new FilterableFilterParser(FilterableFields fields);                       // base DefaultFilterParser.withDefaults()
new FilterableFilterParser(FilterableFields fields, IFilterParser base);   // null rechazado
FilterableFilterParser.of(Product.class);
```

Orden fijo: (1) campo no blank + alias→interno; (2) `!isFilterable` → `INVALID_FIELD`; (3) raw `null`/`""` → `Optional.empty()` **sin** crear condición (no salta el check de campo); (4) delegar base; propagar `FilterException`; (5) operador no permitido → `INVALID_OPERATOR`; (6) reescribir `field`=interno; (7) `Optional` resultado. `roony-specification-query-params` expone overloads aditivos `parse(params, entityType[, aliases[, baseParser]])`; ver su README.

### Nested `a.b`

`@Filterable` en `a` **no** implica `a.b`. Permitir `a.b` si (`nested=true` en `a` **y** `b` filtrable en el tipo anidado de `a`) **o** camino explícito (`a.b` en `filterableFields()`). Chequear raíz vs camino completo; no abrir todo; operadores del **campo hoja**; tipo nested no resoluble ⇒ falla cerrado; protección contra ciclos. Raíz `a` filtrable **no** implica `a.b`. **JPA `a.b` implica join; la allowlist es ortogonal; `page`/`size`/`sort` no.**

### Uso con JPA

```java
FilterableFields fields = FilterableFields.of(Product.class);   // @Filterable en Product; default-deny

FilterExpression expr = /* ... construido ... */;

fields.validateExpression(expr);   // INVALID_FIELD / INVALID_OPERATOR antes de tocar Criteria

Predicate p = new JpaPredicateBuilder()
        .toPredicate(root, query, cb, expr);
```

Para `FilterConditions`, validar cada condición con `fields.validate(condition)`, o construirlas con `FilterableFilterParser`. La allowlist **no es control de acceso BD**: la capa de persistencia no debe confiar solo en ella; construir `Criteria`/`Specification`, **nunca concatenar SQL**; `a.b` en JPA implica join; no loguear valores sensibles; no enumerar al cliente la allowlist; restringir operadores sensibles (`LIKE`, rangos…) por campo y aplicar política aguas abajo; `page`/`size`/`sort` fuera. Ver la sección **Campos filtrables (allowlist)** del README de `roony-specification-core`.

---

## Errores

Todas las excepciones relevantes son `io.github.roony11_1.specification.core.exceptions.FilterException` (extiende `RuntimeException`), con:

```java
FilterErrorCode getCode();
String          getField();
String          getDetail();
FilterException withField(String field);
```

`io.github.roony11_1.specification.core.exceptions.FilterErrorCode` (enum estable; **no hay nueva enumeración en este módulo**; no se enumera la allowlist en el mensaje):

| Código | Cuándo |
| --- | --- |
| `INVALID_FIELD` | Path no resoluble; `null`/blanco; segmento desconocido; campo no filtrable (allowlist, core) |
| `INVALID_OPERATOR` | Operador no soportado (defensa en profundidad; no alcanzable con el enum actual); operador conocido-pero-no-permitido (allowlist, core) |
| `INVALID_VALUE` | Valor no convertible al tipo de la propiedad; error inesperado construyendo el `Predicate` |
| `MISSING_VALUE` | Operador que requiere valor y no lo tiene (`null`/en blanco/`value2`); `IN` vacío (core converter) |
| `INVALID_ARITY` | Número de valores no coincide con el operador (core `FilterCondition`) |
| `INVALID_COLLECTION` | Lista de `IN` mal formada (elemento vacío; core converter) |
| `UNSUPPORTED_TYPE` | Tipo de propiedad no soportado por el converter |

`FilterCondition` (core) valida aridad y campo no nulo/en blanco al construirse. `FilterException` puede construirse con `(code, field, detail[, cause])`, `withField`, etc. Las integraciones superiores (p. ej. `roony-specification-error-spring`, `roony-specification-spring`) adaptan estos errores al mecanismo del framework; **no se tragan** `FilterException` ni se concatena SQL. El módulo no captura `FilterException` del `PathResolver` ni del `IValueConverter`.

Ejemplo de manejo:

```java
try
{
    Predicate p = builder.toPredicate(root, query, cb);
}
catch (FilterException e)
{
    switch (e.getCode())
    {
        case INVALID_FIELD    -> log.warn("Campo inválido: {}", e.getField());
        case INVALID_VALUE    -> log.warn("Valor inválido en {}: {}", e.getField(), e.getDetail());
        default               -> log.error("Error de filtro", e);
    }
}
```

---

## Ejemplo completo

Servicio **JPA directo** (sin Spring): `EntityManager`, Criteria API y `JpaPredicateBuilder`. Funciona con Hibernate, EclipseLink, etc. No se requiere Spring Data ni `roony-specification-spring`.

```java
import java.util.List;

import io.github.roony11_1.specification.core.filter.FilterConditions;
import io.github.roony11_1.specification.core.filter.FilterExpression;
import io.github.roony11_1.specification.jpa.JpaPredicateBuilder;
import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;

public class ProductSearchService
{
    private final EntityManager em;

    public ProductSearchService(EntityManager em) { this.em = em; }

    public List<Product> search(FilterConditions conditions)
    {
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<Product> query = cb.createQuery(Product.class);
        Root<Product> root = query.from(Product.class);

        Predicate predicate = new JpaPredicateBuilder(conditions)
                .toPredicate(root, query, cb);

        query.where(predicate);
        query.orderBy(cb.asc(root.get("id")));

        return em.createQuery(query)
                .setMaxResults(100)
                .getResultList();
    }

    public List<Product> search(FilterExpression expression)
    {
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<Product> query = cb.createQuery(Product.class);
        Root<Product> root = query.from(Product.class);

        Predicate predicate = new JpaPredicateBuilder()
                .toPredicate(root, query, cb, expression);

        query.where(predicate);

        return em.createQuery(query).getResultList();
    }
}
```

---

## Arquitectura

La separación entre `core` y `jpa` mantiene las responsabilidades aisladas:

```text
roony-specification-core
       │ FilterConditions / FilterExpression
       ▼
roony-specification-jpa
       │ Criteria API
       ▼
Jakarta Persistence
       │
       ▼
JPA / Hibernate
```

- `roony-specification-core` define **qué se quiere filtrar** (modelo, semántica, conversión, allowlist opcional).
- `roony-specification-jpa` define **cómo representar ese filtro con JPA** (`Predicate` de Criteria).
- `roony-specification-query-params` interpreta la entrada HTTP → `FilterConditions` / `FilterExpression`.
- `roony-specification-spring` integra con Spring Data JPA mediante `Specification` (módulo aparte; no requerido aquí).

En una aplicación Spring Data JPA típica:

```text
HTTP Query Parameters
       │
       ▼
query-params
       │
       ▼
roony-specification-core
       │
       ▼
roony-specification-jpa
       │
       ▼
roony-specification-spring
       │
       ▼
Spring Data JPA
```

Este módulo **no** contiene lógica específica de Spring, HTTP ni query parameters, y **no** modifica `roony-specification-core`, `roony-specification-query-params`, `roony-specification-spring`, `roony-specification-r2dbc` ni `roony-specification-error-spring`. No es una integración Spring Data por sí mismo.

---

## Dependencias

```text
roony-specification-core   (requerido; 2.4.0)
jakarta.persistence-api    (3.2.0; proporcionado por la app; runtime: Hibernate, EclipseLink, etc.)
```

- `roony-specification-core` 2.4.0 (paquetes `core.filter`, `core.exceptions`, `core.converter`).
- `jakarta.persistence-api` **3.2.0** (`jakarta-persistence.version`; Jakarta EE 11; Spring Boot 4 lo gestiona).
- **No** requiere Spring, Spring Data, Jakarta EE web, ni servidor HTTP.
- Sin nueva dependencia; Java 21.

---

## Proyecto relacionado

- [`roony-specification-core`](https://github.com/Roony11-1/roony-specification-core) — Modelo y semántica de las condiciones de filtrado; `Filterable`/`FilterableModel`/`FilterableFields`/`FilterableFilterParser`; `InMemoryFilter`.
- [`roony-specification-query-params`](https://github.com/Roony11-1/roony-specification-query-params) — Conversión de parámetros HTTP a `FilterConditions`; `QueryParamsExpressionParser`; overloads `entityType`.
- [`roony-specification-spring`](https://github.com/Roony11-1/roony-specification-spring) — Integración con Spring Data JPA mediante `Specification`.
- [`roony-specification-r2dbc`](https://github.com/Roony11-1/roony-specification-r2dbc) — Adaptador para R2DBC.
- [`roony-specification-error-spring`](https://github.com/Roony11-1/roony-specification-error-spring) — Manejo y representación de errores en integraciones Spring compatibles.

## Versionado

El proyecto sigue versionado semántico.

La versión actual es:

```text
2.5.0
```

### Novedades 2.5.0

- Constructores de `JpaPredicateBuilder` con la **clase de entidad directa** (`JpaPredicateBuilder(Producto.class)`, `(conditions, Producto.class)`, `(conditions, Producto.class, converter, resolver)`): activan la allowlist automáticamente.
- `policy(FilterPolicy)` (override puntual) y respeto de `@FilterMode` / `@NotFilterable` de core 2.4.0 (`STRICT` por defecto, `OPEN` opcional).
- `withFilterable(Class<?>)` y `withFilterable(Class<?>, FilterableModel)` quedan `@Deprecated(forRemoval = true)`; siguen funcionando igual durante la 2.x.
- Dependencias: core **2.4.0**.

### Novedades 2.4.0

- Capa fluida de alto nivel en `AbstractFilterBuilder` (core 2.3.0): `equalTo`, `notEqualTo`, `greaterThan`, `greaterThanOrEqualTo`, `lessThan`, `lessThanOrEqualTo`, `between`, `in`, `isNull`, `isNotNull`, `like`, `iLike` y variantes `withWhen` con `BiConsumer`/`Consumer` (incluido el overload compacto `withWhen(valor, (b, valor) -> ...)`); `withCondition`/`withConditions` se mantienen.
- Allowlist unificada: `withFilterable(FilterableFields)`, `withFilterable(Class<?>)` y `withFilterable(Class<?>, FilterableModel)` se heredan del builder abstracto de core.
- Dependencias: core **2.3.0**.

## Migración 1.0.0 → 2.0.0

### Cambios de paquetes de core

| Core 1.1.0 | Core 2.0.0 |
| --- | --- |
| `io.github.roony11_1.specification.core.FilterCondition` | `io.github.roony11_1.specification.core.filter.FilterCondition` |
| `...core.FilterConditions` | `...core.filter.FilterConditions` |
| `...core.FilterOperator` | `...core.filter.FilterOperator` |
| `...core.FilterException` | `...core.exceptions.FilterException` |
| `...core.ValueConverter` | `...core.converter.IValueConverter` + `DefaultValueConverter` |
| `FilterParser.parseAndAdd(...)` | `IFilterParser.parse(...)` → `Optional<FilterCondition>`; `DefaultFilterParser.withDefaults()` (no necesario en JPA) |

### Versiones

| Componente | 1.0.0 | 2.0.0 |
| --- | --- | --- |
| `roony-specification-jpa` | 1.0.0 | **2.0.0** |
| `roony-specification-core` | 1.1.0 | **2.0.0** |
| `jakarta.persistence-api` | 3.1.0 | **3.2.0** (Jakarta EE 11 / Spring Boot 4) |
| Java | 21 | **21** |

### Cambios de conversión

```java
// 1.0.0
ValueConverter.convertValue(javaType, "10");
ValueConverter.convertList(javaType, "1,2,3");

// 2.0.0
new DefaultValueConverter().convert(javaType, "10");
new DefaultValueConverter().convertList(javaType, "1,2,3");
// o inyectado: new JpaPredicateBuilder(myConverter)
```

### Cambios de error

```java
// 1.0.0
throw new FilterException("mensaje", cause);

// 2.0.0
throw new FilterException(FilterErrorCode.INVALID_VALUE, field, "mensaje", cause);
// getCode() / getField() / getDetail(); no se usa FilterException(message, cause) como mecanismo principal
```

### Compatibilidad de API

Toda la API pública de `JpaPredicateBuilder` **se conserva**; no se elimina ninguna firma ni se renombra nada; solo se añade.

**Conservados:**

- `JpaPredicateBuilder()`.
- `JpaPredicateBuilder(FilterConditions)` (`null` → vacío).
- `JpaPredicateBuilder(List<FilterCondition>)`.
- `withCondition(FilterCondition)`.
- `withConditions(List<FilterCondition>)`.
- `toPredicate(Root, CriteriaQuery, CriteriaBuilder)` (semántica vacío→`conjunction`, AND plano intacta; `query` no se usa).

**Aditivos en 2.0.0:**

- `JpaPredicateBuilder(IValueConverter)`.
- `JpaPredicateBuilder(IValueConverter, PathResolver)`.
- `withExpression(FilterExpression)`.
- `toPredicate(Root, CriteriaQuery, CriteriaBuilder, FilterExpression)`.
- `PathResolver` inyectable + `PathResolver.defaultResolver()`.
- `IValueConverter` inyectable.
- Soporte `FilterExpression` (`Condition`/`And`/`Or`/`Not`; `cb.and`/`cb.or`/`cb.not`; `And[]`→`conjunction`; `Or[]`→`disjunction`).
- `FilterConditions.toExpression()` disponible; `FilterConditions` AND no sustituido.
- Semántica **SQL 3VL** (alineada con `InMemoryFilter` de core).
- `ILIKE`, `BETWEEN`, `IN`, `IS_NULL`, `IS_NOT_NULL` incluidos (la 1.0.0 omitía `ILIKE`/`BETWEEN` en la tabla).
- `FilterException` clasificada `FilterErrorCode`; `INVALID_ARITY`, `INVALID_COLLECTION`, `UNSUPPORTED_TYPE`, `INVALID_OPERATOR`…

**Cambio inevitable por core 2.0.0:** los tipos `FilterCondition`, `FilterConditions`, `FilterOperator`, `FilterException` se importan de `core.filter` / `core.exceptions`. `ValueConverter` eliminado.

### Migración de llamadas

```java
// 1.0.0 (README antiguo, no coincidía con la API real)
Predicate p = specificationBuilder.build(conditions, root, cb);

// 1.0.0 (API real) y 2.0.0
Predicate p = new JpaPredicateBuilder(conditions).toPredicate(root, query, cb);
```

### Semántica 1.0.0 → 2.0.0

- `FilterConditions` AND plano sigue; vacío→`cb.conjunction()`.
- **Nuevo:** `FilterExpression` AND + OR + NOT; no XOR; no 2VL; SQL 3VL; `UNKNOWN` no se convierte a `FALSE`; `NOT(EQ)` no se reescribe a `NE`.
- Nested `a.b` sigue; `INVALID_FIELD`; `PathResolver` contrato.
- Conversión `IValueConverter` + `DefaultValueConverter`; `INVALID_VALUE`, `UNSUPPORTED_TYPE`, `MISSING_VALUE`, `INVALID_ARITY`, `INVALID_COLLECTION`.
- Allowlist (`@Filterable`, `FilterableFields`, …) es **core**, opt-in; este módulo no la aplica automáticamente; **no es control acceso BD**.

---

## Notas de estabilidad

- **API estable:** `io.github.roony11_1.specification.jpa.JpaPredicateBuilder` y `io.github.roony11_1.specification.jpa.PathResolver`.
- **API interna:** `io.github.roony11_1.specification.jpa.internal.*` (`DotPathResolver`, `PredicateWalk`, `OperatorDispatcher`, `SwitchOperatorDispatcher`). Son `public` por necesidad técnica, pero **no forman parte del contrato estable**. Pueden cambiar sin aviso entre versiones 2.x. No usar `PredicateWalk`/`SwitchOperatorDispatcher` directamente en código de aplicación.

---

## Qué **no** incluye

- **No** gestiona transacciones ni sesiones de Hibernate.
- **No** aplica la allowlist (`@Filterable` / `FilterableFields`) automáticamente; se aplica en core al construir (ver [Campos filtrables (allowlist)](#campos-filtrables-allowlist)). Un filtro con campo inexistente produce `INVALID_FIELD`, pero un filtro con campo existente siempre se evalúa. **No es control de acceso BD**; construir Criteria, nunca concatenar SQL.
- Usa **3VL del motor SQL**, alineada con `InMemoryFilter` de core (misma expresión ⇒ mismas filas).
- **No** implementa XOR primitivo; se compone con AND + OR + NOT.
- **No** reescribe `NOT(a=x)`→`a<>x`, ni `UNKNOWN`→`FALSE`.
- **No** contiene lógica específica de Spring, HTTP ni query parameters.
- **No** interpreta query parameters ni sintaxis de filtro de texto; recibe `FilterConditions` / `FilterExpression` ya construidas (usa `roony-specification-query-params`).
- **No** requiere Spring ni declara dependencias Spring; **no** es integración Spring Data (`roony-specification-spring` aparte).
- **No** modifica `roony-specification-core`, `roony-specification-query-params`, `roony-specification-spring`, `roony-specification-r2dbc` ni `roony-specification-error-spring`.
- **No** añade nueva dependencia; no publica Maven Central por sí mismo; no commitea cambios por defecto.

---

## Licencia

Este proyecto está disponible bajo la licencia MIT.
