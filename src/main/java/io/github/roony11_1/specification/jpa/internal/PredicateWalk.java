package io.github.roony11_1.specification.jpa.internal;

import java.util.List;

import io.github.roony11_1.specification.core.converter.IValueConverter;
import io.github.roony11_1.specification.core.filter.FilterCondition;
import io.github.roony11_1.specification.core.filter.FilterExpression;
import io.github.roony11_1.specification.jpa.PathResolver;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;

/**
 * Recorre un {@link FilterExpression} y construye el {@link Predicate} equivalente
 * contra Criteria API.
 *
 * <p><strong>Semántica SQL 3VL</strong>: no fuerza 2VL. {@code NOT UNKNOWN = UNKNOWN}.
 * {@code WHERE} solo conserva {@code TRUE}. {@code cb.and/or/not} preservan 3VL
 * de forma nativa; no hay reescritura de {@code NOT(EQ)} a {@code NE}.</p>
 *
 * <p>Empty {@code And[]} → {@code cb.conjunction()}. Empty {@code Or[]} →
 * {@code cb.disjunction()}. {@code Not} vacío no existe (siempre tiene 1 hijo).</p>
 *
 * @implNote Interno. No forma parte del contrato estable de roony-specification-jpa.
 *           Puede cambiar sin aviso entre versiones 2.x.
 */
public final class PredicateWalk 
{
    private final Root<?>            root;
    private final CriteriaBuilder    cb;
    private final PathResolver       pathResolver;
    private final OperatorDispatcher dispatcher;
    private final IValueConverter    converter;

    public PredicateWalk(Root<?> root, CriteriaBuilder cb,
        PathResolver pathResolver, OperatorDispatcher dispatcher, IValueConverter converter)
    {
        this.root         = root;
        this.cb           = cb;
        this.pathResolver = pathResolver;
        this.dispatcher   = dispatcher;
        this.converter    = converter;
    }

    public Predicate walk(FilterExpression expression)
    {
        if (expression == null)
            return cb.conjunction();

        if (expression instanceof FilterExpression.Condition c)
            return visitCondition(c);
        
        if (expression instanceof FilterExpression.And a)
            return visitAnd(a);

        if (expression instanceof FilterExpression.Or o)
            return visitOr(o);

        if (expression instanceof FilterExpression.Not n)
            return visitNot(n);

        // Red de seguridad: solo alcanzable si FilterExpression NO es sealed.
        throw new IllegalStateException("Unknown FilterExpression type: " + expression.getClass().getName());
    }

    private Predicate visitCondition(FilterExpression.Condition c)
    {
        return buildLeaf(c.condition());
    }

    private Predicate visitAnd(FilterExpression.And and)
    {
        List<FilterExpression> children = and.children();

        if (children.isEmpty())
            return cb.conjunction();

        Predicate[] preds = new Predicate[children.size()];

        for (int i = 0; i < preds.length; i++)
        {
            preds[i] = walk(children.get(i));
        }
        return cb.and(preds);
    }

    private Predicate visitOr(FilterExpression.Or or)
    {
        List<FilterExpression> children = or.children();

        if (children.isEmpty())
            return cb.disjunction();

        Predicate[] preds = new Predicate[children.size()];

        for (int i = 0; i < preds.length; i++)
        {
            preds[i] = walk(children.get(i));
        }

        return cb.or(preds);
    }

    private Predicate visitNot(FilterExpression.Not not)
    {
        return cb.not(walk(not.child()));
    }

    private Predicate buildLeaf(FilterCondition condition)
    {
        Path<?> path = pathResolver.resolve(root, condition.getField());
        return dispatcher
            .build(cb, path, condition, converter);
    }
}
