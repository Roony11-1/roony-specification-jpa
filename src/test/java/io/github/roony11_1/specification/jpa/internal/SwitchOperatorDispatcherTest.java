package io.github.roony11_1.specification.jpa.internal;

import io.github.roony11_1.specification.core.converter.DefaultValueConverter;
import io.github.roony11_1.specification.core.converter.IValueConverter;
import io.github.roony11_1.specification.core.exceptions.FilterErrorCode;
import io.github.roony11_1.specification.core.exceptions.FilterException;
import io.github.roony11_1.specification.core.filter.FilterCondition;
import io.github.roony11_1.specification.core.filter.FilterOperator;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SuppressWarnings({"rawtypes", "unchecked"})
class SwitchOperatorDispatcherTest
{
    private final SwitchOperatorDispatcher dispatcher = new SwitchOperatorDispatcher();
    private final IValueConverter converter = new DefaultValueConverter();

    private CriteriaBuilder cb;
    private Path<Object> path;
    private Predicate result;

    @BeforeEach
    void setUp()
    {
        cb = mock(CriteriaBuilder.class);
        path = mock(Path.class);
        result = mock(Predicate.class);

        when(path.getJavaType()).thenReturn((Class) String.class);
        when(path.as(any(Class.class))).thenReturn((Path) path);
    }

    private Predicate build(FilterCondition condition)
    {
        return dispatcher.build(cb, path, condition, converter);
    }

    // ---- EQ / NE / comparisons ----

    @Test
    void eqBuildsEqual()
    {
        when(cb.equal(any(Expression.class), any(Object.class))).thenReturn(result);

        assertThat(build(new FilterCondition("name", FilterOperator.EQ, "x"))).isSameAs(result);
        verify(cb).equal(same(path), eq("x"));
    }

    @Test
    void valueIsConvertedToPropertyJavaType()
    {
        when(path.getJavaType()).thenReturn((Class) Integer.class);
        when(cb.equal(any(Expression.class), any(Object.class))).thenReturn(result);

        build(new FilterCondition("age", FilterOperator.EQ, "25"));

        verify(cb).equal(same(path), eq(25));
    }

    @Test
    void neBuildsNotEqual()
    {
        when(cb.notEqual(any(Expression.class), any(Object.class))).thenReturn(result);

        assertThat(build(new FilterCondition("name", FilterOperator.NE, "x"))).isSameAs(result);
        verify(cb).notEqual(same(path), eq("x"));
    }

    @Test
    void gtBuildsGreaterThan()
    {
        build(new FilterCondition("name", FilterOperator.GT, "m"));

        verify(cb).greaterThan(any(Expression.class), eq("m"));
    }

    @Test
    void gteBuildsGreaterThanOrEqualTo()
    {
        build(new FilterCondition("name", FilterOperator.GTE, "m"));

        verify(cb).greaterThanOrEqualTo(any(Expression.class), eq("m"));
    }

    @Test
    void ltBuildsLessThan()
    {
        build(new FilterCondition("name", FilterOperator.LT, "m"));

        verify(cb).lessThan(any(Expression.class), eq("m"));
    }

    @Test
    void lteBuildsLessThanOrEqualTo()
    {
        build(new FilterCondition("name", FilterOperator.LTE, "m"));

        verify(cb).lessThanOrEqualTo(any(Expression.class), eq("m"));
    }

    // ---- LIKE / ILIKE ----

    @Test
    void likeWrapsRawInPercentsWithoutConverting()
    {
        when(cb.like(any(Expression.class), any(String.class))).thenReturn(result);

        build(new FilterCondition("name", FilterOperator.LIKE, "Phone"));

        verify(cb).like(any(Expression.class), eq("%Phone%"));
    }

    @Test
    void ilikeLowercasesColumnAndRaw()
    {
        when(cb.like(any(Expression.class), any(String.class))).thenReturn(result);
        Expression<String> lowered = mock(Expression.class);
        when(cb.lower(any(Expression.class))).thenReturn(lowered);

        build(new FilterCondition("name", FilterOperator.ILIKE, "PHONE"));

        verify(cb).lower(any(Expression.class));
        verify(cb).like(same(lowered), eq("%phone%"));
    }

    // ---- IN ----

    @Test
    void inConvertsListAndUsesPathIn()
    {
        when(path.in(any(java.util.Collection.class))).thenReturn(result);
        when(path.getJavaType()).thenReturn((Class) Integer.class);

        assertThat(build(new FilterCondition("id", FilterOperator.IN, "1,2,3"))).isSameAs(result);

        ArgumentCaptor<java.util.Collection> captor = ArgumentCaptor.forClass(java.util.Collection.class);
        verify(path).in(captor.capture());
        assertThat(captor.getValue()).containsExactly(1, 2, 3);
    }

    @Test
    void inAcceptsTypedCollectionWithoutGoingThroughString()
    {
        when(path.in(any(java.util.Collection.class))).thenReturn(result);
        when(path.getJavaType()).thenReturn((Class) Integer.class);

        assertThat(build(new FilterCondition("id", FilterOperator.IN, java.util.List.of(1, 2, 3)))).isSameAs(result);

        ArgumentCaptor<java.util.Collection> captor = ArgumentCaptor.forClass(java.util.Collection.class);
        verify(path).in(captor.capture());
        assertThat(captor.getValue()).containsExactly(1, 2, 3);
    }

    @Test
    void eqAcceptsAlreadyTypedValue()
    {
        when(path.getJavaType()).thenReturn((Class) Integer.class);
        when(cb.equal(any(Expression.class), any(Object.class))).thenReturn(result);

        build(new FilterCondition("age", FilterOperator.EQ, 25));

        verify(cb).equal(same(path), eq(25));
    }

    @Test
    void betweenAcceptsAlreadyTypedValues()
    {
        when(cb.between(any(Expression.class), any(Comparable.class), any(Comparable.class))).thenReturn(result);
        when(path.getJavaType()).thenReturn((Class) Integer.class);

        build(new FilterCondition("price", FilterOperator.BETWEEN, 10, 20));

        verify(cb).between(any(Expression.class), eq(10), eq(20));
    }

    @Test
    void inEmptyElementIsInvalidCollection()
    {
        assertThatThrownBy(() -> build(new FilterCondition("id", FilterOperator.IN, "1,,3")))
                .isInstanceOf(FilterException.class)
                .extracting(e -> ((FilterException) e).getCode())
                .isEqualTo(FilterErrorCode.INVALID_COLLECTION);
    }

    // ---- BETWEEN ----

    @Test
    void betweenConvertsBothBoundsInclusive()
    {
        when(cb.between(any(Expression.class), any(Comparable.class), any(Comparable.class))).thenReturn(result);
        when(path.getJavaType()).thenReturn((Class) Integer.class);

        assertThat(build(new FilterCondition("price", FilterOperator.BETWEEN, "10", "20"))).isSameAs(result);

        verify(cb).between(any(Expression.class), eq(10), eq(20));
    }

    // ---- IS_NULL / IS_NOT_NULL ----

    @Test
    void isNullBuildsIsNull()
    {
        when(cb.isNull(any(Expression.class))).thenReturn(result);

        assertThat(build(new FilterCondition("name", FilterOperator.IS_NULL, null))).isSameAs(result);
        verify(cb).isNull(same(path));
    }

    @Test
    void isNotNullBuildsIsNotNull()
    {
        when(cb.isNotNull(any(Expression.class))).thenReturn(result);

        assertThat(build(new FilterCondition("name", FilterOperator.IS_NOT_NULL, null))).isSameAs(result);
        verify(cb).isNotNull(same(path));
    }

    // ---- errores ----

    @Test
    void invalidValueIsRethrownAsFilterException()
    {
        when(path.getJavaType()).thenReturn((Class) Integer.class);

        assertThatThrownBy(() -> build(new FilterCondition("age", FilterOperator.EQ, "abc")))
                .isInstanceOf(FilterException.class)
                .extracting(e -> ((FilterException) e).getCode())
                .isEqualTo(FilterErrorCode.INVALID_VALUE);
    }

    @Test
    void unexpectedRuntimeExceptionIsWrappedAsInvalidValue()
    {
        when(cb.equal(any(Expression.class), any(Object.class))).thenThrow(new IllegalStateException("boom"));

        assertThatThrownBy(() -> build(new FilterCondition("name", FilterOperator.EQ, "x")))
                .isInstanceOf(FilterException.class)
                .extracting(e -> ((FilterException) e).getCode())
                .isEqualTo(FilterErrorCode.INVALID_VALUE);
    }

    @Test
    void filterExceptionFromCriteriaIsNotDoubleWrapped()
    {
        FilterException original = new FilterException(FilterErrorCode.INVALID_FIELD, "name", "nope");
        when(cb.equal(any(Expression.class), any(Object.class))).thenThrow(original);

        assertThatThrownBy(() -> build(new FilterCondition("name", FilterOperator.EQ, "x")))
                .isSameAs(original);
    }
}
