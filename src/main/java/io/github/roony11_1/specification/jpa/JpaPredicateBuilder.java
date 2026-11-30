package io.github.roony11_1.specification.jpa;

import java.util.List;

import io.github.roony11_1.specification.core.converter.DefaultValueConverter;
import io.github.roony11_1.specification.core.converter.IValueConverter;
import io.github.roony11_1.specification.core.filter.FilterCondition;
import io.github.roony11_1.specification.core.filter.FilterConditions;
import io.github.roony11_1.specification.core.filter.FilterExpression;
import io.github.roony11_1.specification.jpa.internal.PredicateWalk;
import io.github.roony11_1.specification.jpa.internal.SwitchOperatorDispatcher;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;

public final class JpaPredicateBuilder
{
    private final FilterConditions conditions;
    private final IValueConverter converter;
    private final PathResolver pathResolver;
    private       FilterExpression expression;

    private JpaPredicateBuilder(FilterConditions conditions, IValueConverter converter, PathResolver pathResolver)
    {
        this.conditions   = conditions   != null ? conditions   : new FilterConditions();
        this.converter    = converter    != null ? converter    : new DefaultValueConverter();
        this.pathResolver = pathResolver != null ? pathResolver : PathResolver.defaultResolver();
        this.expression   = null;
    }

    public JpaPredicateBuilder() { this(null, null, null); }
    public JpaPredicateBuilder(FilterConditions conditions) { this(conditions, null, null); }
    public JpaPredicateBuilder(List<FilterCondition> conditions) { this(new FilterConditions(conditions), null, null); }
    public JpaPredicateBuilder(IValueConverter converter) { this(null, converter, null); }
    public JpaPredicateBuilder(IValueConverter converter, PathResolver pathResolver) { this(null, converter, pathResolver); }

    public JpaPredicateBuilder withCondition(FilterCondition condition)
    {
        this.conditions.add(condition);
        return this;
    }

    public JpaPredicateBuilder withConditions(List<FilterCondition> conditions)
    {
        this.conditions.addAll(conditions);
        return this;
    }

    public JpaPredicateBuilder withExpression(FilterExpression expression)
    {
        this.expression = expression;
        return this;
    }

    public Predicate toPredicate(Root<?> root, CriteriaQuery<?> query, CriteriaBuilder cb)
    {
        return toPredicate(root, query, cb, resolveEffectiveExpression());
    }

    public Predicate toPredicate(Root<?> root, CriteriaQuery<?> query, CriteriaBuilder cb, FilterExpression expression)
    {
        return new PredicateWalk(root, cb, pathResolver, new SwitchOperatorDispatcher(), converter)
                .walk(expression);
    }

    private FilterExpression resolveEffectiveExpression()
    {
        if (this.expression == null)
            return conditions.toExpression();

        if (conditions.isEmpty())
            return this.expression;

        return FilterExpression
            .and(conditions.toExpression(), this.expression);
    }
}