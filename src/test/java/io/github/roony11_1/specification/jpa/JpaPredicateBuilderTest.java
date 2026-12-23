package io.github.roony11_1.specification.jpa;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import io.github.roony11_1.specification.core.converter.DefaultValueConverter;
import io.github.roony11_1.specification.core.filter.FilterCondition;
import io.github.roony11_1.specification.core.filter.FilterConditions;
import io.github.roony11_1.specification.core.filter.FilterExpression;
import io.github.roony11_1.specification.core.filter.FilterOperator;
import io.github.roony11_1.specification.core.filter.Filterable;
import io.github.roony11_1.specification.core.filter.FilterableFields;
import io.github.roony11_1.specification.core.filter.FilterMode;
import io.github.roony11_1.specification.core.filter.FilterPolicy;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SuppressWarnings({"rawtypes", "unchecked"})
class JpaPredicateBuilderTest
{
    private CriteriaBuilder cb;
    private CriteriaQuery<?> query;
    private Root<?> root;
    private Path<Object> path;
    private Predicate conjunction;
    private Predicate equalResult;
    private Predicate notEqualResult;
    private Predicate andResult;
    private PathResolver resolver;

    @BeforeEach
    void setUp()
    {
        cb = mock(CriteriaBuilder.class);
        query = mock(CriteriaQuery.class);
        root = mock(Root.class);
        path = mock(Path.class);
        conjunction = mock(Predicate.class);
        equalResult = mock(Predicate.class);
        notEqualResult = mock(Predicate.class);
        andResult = mock(Predicate.class);

        when(path.getJavaType()).thenReturn((Class) String.class);
        when(path.as(any(Class.class))).thenReturn((Path) path);
        when(cb.conjunction()).thenReturn(conjunction);
        when(cb.equal(any(Expression.class), any(Object.class))).thenReturn(equalResult);
        when(cb.notEqual(any(Expression.class), any(Object.class))).thenReturn(notEqualResult);
        when(cb.and(any(Predicate[].class))).thenReturn(andResult);

        resolver = (r, field) -> (Path) path;
    }

    private JpaPredicateBuilder builder()
    {
        return new JpaPredicateBuilder(new DefaultValueConverter(), resolver);
    }

    private List<Predicate[]> captureAndArrays()
    {
        ArgumentCaptor<Predicate[]> captor = ArgumentCaptor.forClass(Predicate[].class);
        verify(cb, atLeastOnce()).and(captor.capture());
        return captor.getAllValues();
    }

    // ---- constructores ----

    @Test
    void emptyConditionsProduceConjunction()
    {
        Predicate p = builder().toPredicate(root, query, cb);

        assertThat(p).isSameAs(conjunction);
        verify(cb).conjunction();
    }

    @Test
    void nullFilterConditionsAreTreatedAsEmpty()
    {
        Predicate p = new JpaPredicateBuilder((FilterConditions) null).toPredicate(root, query, cb);

        assertThat(p).isSameAs(conjunction);
    }

    @Test
    void nullConditionsListIsTreatedAsEmpty()
    {
        Predicate p = new JpaPredicateBuilder((List<FilterCondition>) null).toPredicate(root, query, cb);

        assertThat(p).isSameAs(conjunction);
    }

    @Test
    void nullIndividualConditionIsRejected()
    {
        assertThatNullPointerException().isThrownBy(() -> builder().withCondition(null));
    }

    static class Filtrable
    {
        @Filterable
        String nombre;

        String secreto;
    }

    @Test
    void withFilterableRechazaCampoNoFiltrable()
    {
        var builderConAllowlist = builder()
                .withFilterable(Filtrable.class)
                .equalTo("secreto", "x");

        assertThatThrownBy(() -> builderConAllowlist.toPredicate(root, query, cb))
                .isInstanceOf(io.github.roony11_1.specification.core.exceptions.FilterException.class)
                .extracting(e -> ((io.github.roony11_1.specification.core.exceptions.FilterException) e).getCode())
                .isEqualTo(io.github.roony11_1.specification.core.exceptions.FilterErrorCode.INVALID_FIELD);
    }

    @Test
    void constructorConClaseAplicaAllowlistStrictPorDefecto()
    {
        var builder = new JpaPredicateBuilder(Filtrable.class)
                .equalTo("secreto", "x");

        assertThatThrownBy(() -> builder.toPredicate(root, query, cb))
                .isInstanceOf(io.github.roony11_1.specification.core.exceptions.FilterException.class)
                .extracting(e -> ((io.github.roony11_1.specification.core.exceptions.FilterException) e).getCode())
                .isEqualTo(io.github.roony11_1.specification.core.exceptions.FilterErrorCode.INVALID_FIELD);
    }

    @Test
    void constructorConClaseYPoliticaOpenPermiteCampoSinAnotacion()
    {
        when(root.get("secreto")).thenReturn((Path) path);

        Predicate p = new JpaPredicateBuilder(Filtrable.class)
                .policy(FilterPolicy.OPEN)
                .equalTo("secreto", "x")
                .toPredicate(root, query, cb);

        assertThat(p).isSameAs(andResult);
        verify(cb).equal(path, "x");
    }

    @FilterMode(FilterPolicy.OPEN)
    static class Abierta
    {
        @Filterable
        String nombre;
        String libre;
    }

    @Test
    void filterModeOpenEnElModeloSeRespetaEnElConstructor()
    {
        when(root.get("libre")).thenReturn((Path) path);

        Predicate p = new JpaPredicateBuilder(Abierta.class)
                .equalTo("libre", "x")
                .toPredicate(root, query, cb);

        assertThat(p).isSameAs(andResult);
    }

    @Test
    void nullConverterFallsBackToDefault()
    {
        Predicate p = new JpaPredicateBuilder(null, resolver)
                .withCondition(new FilterCondition("name", FilterOperator.EQ, "x"))
                .toPredicate(root, query, cb);

        verify(cb).equal(path, "x");
        assertThat(p).isSameAs(andResult);
    }

    @Test
    void nullPathResolverFallsBackToDefault()
    {
        assertThat(new JpaPredicateBuilder(new DefaultValueConverter(), null)).isNotNull();
    }

    @Test
    void noArgConstructorProducesConjunction()
    {
        Predicate p = new JpaPredicateBuilder().toPredicate(root, query, cb);

        assertThat(p).isSameAs(conjunction);
    }

    // ---- FilterConditions AND ----

    @Test
    void singleConditionBuildsEqualityWrappedInAnd()
    {
        Predicate p = builder()
                .withCondition(new FilterCondition("name", FilterOperator.EQ, "x"))
                .toPredicate(root, query, cb);

        verify(cb).equal(path, "x");
        assertThat(p).isSameAs(andResult);
        assertThat(captureAndArrays()).anySatisfy(arr -> assertThat(arr).hasSize(1));
    }

    @Test
    void constructorWithConditionsKeepsThem()
    {
        FilterConditions conditions = new FilterConditions();
        conditions.add(new FilterCondition("name", FilterOperator.EQ, "x"));

        when(root.get("name")).thenReturn((Path) path); // DotPathResolver por defecto sobre root

        new JpaPredicateBuilder(conditions).toPredicate(root, query, cb);

        verify(cb).equal(path, "x");
    }

    @Test
    void constructorWithListKeepsThem()
    {
        JpaPredicateBuilder b = new JpaPredicateBuilder(
                List.of(new FilterCondition("name", FilterOperator.EQ, "x")));

        assertThat(b).isNotNull();
    }

    @Test
    void multipleConditionsAreCombinedWithAnd()
    {
        builder()
                .withCondition(new FilterCondition("name", FilterOperator.EQ, "x"))
                .withCondition(new FilterCondition("name", FilterOperator.NE, "y"))
                .toPredicate(root, query, cb);

        assertThat(captureAndArrays()).anySatisfy(arr -> assertThat(arr).hasSize(2));
    }

    @Test
    void withConditionsAppendsAllAndIsFluent()
    {
        JpaPredicateBuilder b = builder();
        FilterCondition c1 = new FilterCondition("name", FilterOperator.EQ, "x");
        FilterCondition c2 = new FilterCondition("name", FilterOperator.NE, "y");

        assertThat(b.withConditions(List.of(c1, c2))).isSameAs(b);
        assertThat(b.withCondition(c1)).isSameAs(b);

        b.toPredicate(root, query, cb);

        assertThat(captureAndArrays()).anySatisfy(arr -> assertThat(arr).hasSize(3));
    }

    @Test
    void withConditionsNullIsNoOp()
    {
        Predicate p = builder().withConditions((List<FilterCondition>) null).toPredicate(root, query, cb);

        assertThat(p).isSameAs(conjunction);
    }

    @Test
    void withFilterConditionsAppendsAllAndIsFluent()
    {
        JpaPredicateBuilder b = builder();
        FilterConditions extra = FilterConditions.of(
                new FilterCondition("name", FilterOperator.EQ, "x"),
                new FilterCondition("name", FilterOperator.NE, "y")
        );

        assertThat(b.withConditions(extra)).isSameAs(b);

        b.toPredicate(root, query, cb);

        verify(cb).equal(path, "x");
        verify(cb).notEqual(path, "y");
        assertThat(captureAndArrays()).anySatisfy(arr -> assertThat(arr).hasSize(2));
    }

    // ---- ergonomia (AbstractFilterBuilder) ----

    @Test
    void withWhenPredicateSkipsNullAndFailingPredicateAndAppliesWhenValid()
    {
        AtomicInteger mapperCalls = new AtomicInteger();

        JpaPredicateBuilder b = builder()
                .withWhen((String) null, v -> !v.isBlank(), v -> {
                    mapperCalls.incrementAndGet();
                    return new FilterCondition("name", FilterOperator.EQ, v);
                })
                .withWhen("   ", v -> !v.isBlank(), v -> {
                    mapperCalls.incrementAndGet();
                    return new FilterCondition("name", FilterOperator.EQ, v);
                })
                .withWhen("laptop", v -> !v.isBlank(), v -> {
                    mapperCalls.incrementAndGet();
                    return new FilterCondition("name", FilterOperator.EQ, v);
                });

        Predicate p = b.toPredicate(root, query, cb);

        assertThat(mapperCalls.get()).isEqualTo(1);
        assertThat(p).isSameAs(andResult);
        verify(cb).equal(path, "laptop");
        verify(cb, never()).notEqual(any(Expression.class), any(Object.class));
    }

    @Test
    void withWhenBooleanEvaluatesSupplierLazily()
    {
        AtomicBoolean supplierCalled = new AtomicBoolean(false);

        Predicate skipped = builder()
                .withWhen(false, () -> {
                    supplierCalled.set(true);
                    return new FilterCondition("name", FilterOperator.EQ, "x");
                })
                .toPredicate(root, query, cb);

        assertThat(supplierCalled).isFalse();
        assertThat(skipped).isSameAs(conjunction);

        Predicate applied = builder()
                .withWhen(true, () -> {
                    supplierCalled.set(true);
                    return new FilterCondition("name", FilterOperator.EQ, "x");
                })
                .toPredicate(root, query, cb);

        assertThat(supplierCalled).isTrue();
        assertThat(applied).isSameAs(andResult);
        verify(cb).equal(path, "x");
    }

    @Test
    void withGroupEmptyIsNoOpAndNonEmptyAddsConditions()
    {
        Predicate empty = builder()
                .withGroup(group -> { /* sin condiciones */ })
                .toPredicate(root, query, cb);

        assertThat(empty).isSameAs(conjunction);

        Predicate nonEmpty = builder()
                .withGroup(group -> group
                        .add(new FilterCondition("name", FilterOperator.EQ, "x"))
                        .add(new FilterCondition("name", FilterOperator.NE, "y")))
                .toPredicate(root, query, cb);

        assertThat(nonEmpty).isSameAs(andResult);
        assertThat(captureAndArrays()).anySatisfy(arr -> assertThat(arr).hasSize(2));
    }

    // ---- FilterExpression ----

    @Test
    void withExpressionIsFluent()
    {
        JpaPredicateBuilder b = builder();
        FilterExpression expr = FilterExpression.condition(new FilterCondition("name", FilterOperator.EQ, "x"));

        assertThat(b.withExpression(expr)).isSameAs(b);
    }

    @Test
    void expressionAloneWhenNoConditions()
    {
        FilterExpression expr = FilterExpression.condition(new FilterCondition("name", FilterOperator.EQ, "x"));

        builder().withExpression(expr).toPredicate(root, query, cb);

        verify(cb).equal(path, "x");
        verify(cb, never()).and(any(Predicate[].class));
    }

    @Test
    void conditionsAndExpressionAreCombinedWithAnd()
    {
        FilterExpression expr = FilterExpression.condition(new FilterCondition("name", FilterOperator.NE, "y"));

        builder()
                .withCondition(new FilterCondition("name", FilterOperator.EQ, "x"))
                .withExpression(expr)
                .toPredicate(root, query, cb);

        // condiciones -> And(...); combinado -> And(conditions, expression) = arbol con 2 hijas
        assertThat(captureAndArrays()).anySatisfy(arr -> assertThat(arr).hasSize(2));
    }

    @Test
    void withExpressionNullClearsExpression()
    {
        Predicate p = builder()
                .withExpression(FilterExpression.and()) // And vacio
                .withExpression(null)
                .toPredicate(root, query, cb);

        assertThat(p).isSameAs(conjunction);
        verify(cb).conjunction();
    }

    @Test
    void additiveOverloadUsesOnlyGivenExpressionIgnoringAccumulated()
    {
        FilterExpression expr = FilterExpression.condition(new FilterCondition("name", FilterOperator.NE, "y"));

        Predicate p = builder()
                .withCondition(new FilterCondition("name", FilterOperator.EQ, "x"))
                .withExpression(FilterExpression.or())
                .toPredicate(root, query, cb, expr);

        // solo se construye la hoja de 'expr'; no se combina con lo acumulado
        assertThat(p).isSameAs(notEqualResult);
        verify(cb).notEqual(any(Expression.class), any(Object.class));
        verify(cb, never()).and(any(Predicate[].class));
        verify(cb, never()).equal(any(Expression.class), any(Object.class));
    }

    @Test
    void additiveOverloadNullExpressionProducesConjunction()
    {
        Predicate p = builder()
                .withCondition(new FilterCondition("name", FilterOperator.EQ, "x"))
                .toPredicate(root, query, cb, null);

        assertThat(p).isSameAs(conjunction);
        verify(cb).conjunction();
        verify(cb, never()).and(any(Predicate[].class));
    }
}