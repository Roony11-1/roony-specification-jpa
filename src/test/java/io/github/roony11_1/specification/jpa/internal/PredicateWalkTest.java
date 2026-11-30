package io.github.roony11_1.specification.jpa.internal;

import io.github.roony11_1.specification.core.converter.IValueConverter;
import io.github.roony11_1.specification.core.filter.FilterCondition;
import io.github.roony11_1.specification.core.filter.FilterExpression;
import io.github.roony11_1.specification.core.filter.FilterOperator;
import io.github.roony11_1.specification.jpa.PathResolver;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SuppressWarnings({"rawtypes", "unchecked"})
class PredicateWalkTest
{
    private CriteriaBuilder cb;
    private Root<?> root;
    private IValueConverter converter;
    private Predicate conjunction;
    private Predicate disjunction;
    private Predicate leaf;
    private Predicate andResult;
    private Predicate orResult;
    private Predicate notResult;
    private PathResolver resolver;
    private OperatorDispatcher dispatcher;
    private PredicateWalk walk;

    @BeforeEach
    void setUp()
    {
        cb = mock(CriteriaBuilder.class);
        root = mock(Root.class);
        converter = mock(IValueConverter.class);
        conjunction = mock(Predicate.class);
        disjunction = mock(Predicate.class);
        leaf = mock(Predicate.class);
        andResult = mock(Predicate.class);
        orResult = mock(Predicate.class);
        notResult = mock(Predicate.class);

        when(cb.conjunction()).thenReturn(conjunction);
        when(cb.disjunction()).thenReturn(disjunction);
        when(cb.and(any(Predicate[].class))).thenReturn(andResult);
        when(cb.or(any(Predicate[].class))).thenReturn(orResult);
        when(cb.not(any(Expression.class))).thenReturn(notResult);

        Path<Object> path = mock(Path.class);
        resolver = (r, field) -> (Path) path;
        dispatcher = (criteriaBuilder, p, condition, conv) -> leaf;
        walk = new PredicateWalk(root, cb, resolver, dispatcher, converter);
    }

    private static FilterExpression leaf(String field)
    {
        return FilterExpression.condition(new FilterCondition(field, FilterOperator.EQ, "x"));
    }

    @Test
    void nullExpressionProducesConjunction()
    {
        assertThat(walk.walk(null)).isSameAs(conjunction);
    }

    @Test
    void conditionDelegatesToDispatcher()
    {
        FilterCondition condition = new FilterCondition("name", FilterOperator.EQ, "x");

        assertThat(walk.walk(FilterExpression.condition(condition))).isSameAs(leaf);
    }

    @Test
    void emptyAndProducesConjunction()
    {
        assertThat(walk.walk(FilterExpression.and())).isSameAs(conjunction);
        verify(cb).conjunction();
    }

    @Test
    void emptyOrProducesDisjunction()
    {
        assertThat(walk.walk(FilterExpression.or())).isSameAs(disjunction);
        verify(cb).disjunction();
    }

    @Test
    void andCombinesChildrenWithCbAnd()
    {
        FilterExpression expr = FilterExpression.and(leaf("a"), leaf("b"));

        assertThat(walk.walk(expr)).isSameAs(andResult);

        ArgumentCaptor<Predicate[]> captor = ArgumentCaptor.forClass(Predicate[].class);
        verify(cb).and(captor.capture());
        assertThat(captor.getValue()).hasSize(2);
    }

    @Test
    void orCombinesChildrenWithCbOr()
    {
        FilterExpression expr = FilterExpression.or(leaf("a"), leaf("b"), leaf("c"));

        assertThat(walk.walk(expr)).isSameAs(orResult);

        ArgumentCaptor<Predicate[]> captor = ArgumentCaptor.forClass(Predicate[].class);
        verify(cb).or(captor.capture());
        assertThat(captor.getValue()).hasSize(3);
    }

    @Test
    void notNegatesChildWithCbNot()
    {
        assertThat(walk.walk(FilterExpression.not(leaf("a")))).isSameAs(notResult);
        verify(cb).not(leaf);
    }

    @Test
    void notEmptyAndNegatesConjunction()
    {
        walk.walk(FilterExpression.not(FilterExpression.and()));

        verify(cb).not(conjunction);
    }

    @Test
    void notEmptyOrNegatesDisjunction()
    {
        walk.walk(FilterExpression.not(FilterExpression.or()));

        verify(cb).not(disjunction);
    }

    @Test
    void nestedExpressionsAreRecursive()
    {
        // (a AND b) OR NOT (c AND d)
        FilterExpression expr = FilterExpression.or(
                FilterExpression.and(leaf("a"), leaf("b")),
                FilterExpression.not(FilterExpression.and(leaf("c"), leaf("d"))));

        walk.walk(expr);

        verify(cb, atLeastOnce()).and(any(Predicate[].class));
        verify(cb).or(any(Predicate[].class));
        verify(cb).not(any(Expression.class));
    }
}
