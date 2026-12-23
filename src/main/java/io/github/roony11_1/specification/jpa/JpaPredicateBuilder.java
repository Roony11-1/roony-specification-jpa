package io.github.roony11_1.specification.jpa;

import java.util.List;

import io.github.roony11_1.specification.core.converter.DefaultValueConverter;
import io.github.roony11_1.specification.core.converter.IValueConverter;
import io.github.roony11_1.specification.core.filter.AbstractFilterBuilder;
import io.github.roony11_1.specification.core.filter.FilterCondition;
import io.github.roony11_1.specification.core.filter.FilterConditions;
import io.github.roony11_1.specification.core.filter.FilterExpression;
import io.github.roony11_1.specification.jpa.internal.PredicateWalk;
import io.github.roony11_1.specification.jpa.internal.SwitchOperatorDispatcher;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;

public final class JpaPredicateBuilder extends AbstractFilterBuilder<JpaPredicateBuilder>
{
    private final IValueConverter converter;
    private final PathResolver pathResolver;

    private JpaPredicateBuilder(
        FilterConditions conditions, Class<?> entityType,
        IValueConverter converter, PathResolver pathResolver)
    {
        super(conditions, entityType);
        this.converter    = converter    != null ? converter    : new DefaultValueConverter();
        this.pathResolver = pathResolver != null ? pathResolver : PathResolver.defaultResolver();
    }

    public JpaPredicateBuilder() { this(null, null, null, null); }
    public JpaPredicateBuilder(FilterConditions conditions) { this(conditions, null, null, null); }
    public JpaPredicateBuilder(List<FilterCondition> conditions) { this(new FilterConditions(conditions), null, null, null); }
    public JpaPredicateBuilder(IValueConverter converter) { this(null, null, converter, null); }
    public JpaPredicateBuilder(IValueConverter converter, PathResolver pathResolver) { this(null, null, converter, pathResolver); }

    /** Builder con allowlist del modelo (por defecto {@link io.github.roony11_1.specification.core.filter.FilterPolicy#STRICT}). */
    public JpaPredicateBuilder(Class<?> entityType) { this(null, entityType, null, null); }
    public JpaPredicateBuilder(FilterConditions conditions, Class<?> entityType) { this(conditions, entityType, null, null); }
    public JpaPredicateBuilder(List<FilterCondition> conditions, Class<?> entityType) { this(new FilterConditions(conditions), entityType, null, null); }
    public JpaPredicateBuilder(Class<?> entityType, IValueConverter converter) { this(null, entityType, converter, null); }
    public JpaPredicateBuilder(Class<?> entityType, IValueConverter converter, PathResolver pathResolver) { this(null, entityType, converter, pathResolver); }

    @Override
    protected JpaPredicateBuilder self()
    {
        return this;
    }

    @Override
    public JpaPredicateBuilder withConditions(List<FilterCondition> conditions)
    {
        if (conditions != null)
            conditions().addAll(conditions);
        
        return this;
    }

    public JpaPredicateBuilder withConditions(FilterConditions conditions)
    {
        if (conditions != null)
            conditions().addAll(conditions.getConditions());

        return this;
    }

    public Predicate toPredicate(Root<?> root, CriteriaQuery<?> query, CriteriaBuilder cb)
    {
        return toPredicate(root, query, cb, resolveEffectiveExpression());
    }

    public Predicate toPredicate(Root<?> root, CriteriaQuery<?> query, CriteriaBuilder cb, FilterExpression expression)
    {
        validateExpression(expression);

        return new PredicateWalk(root, cb, pathResolver, new SwitchOperatorDispatcher(), converter)
                .walk(expression);
    }
}