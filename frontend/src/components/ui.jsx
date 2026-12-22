import { useEffect } from 'react'
import Icon from './Icon'

/** Reusable building blocks: card, button, badge, field, modal, states. */

export function Card({ title, actions, children, footer, className = '', padded = false }) {
  return (
    <section className={`card${className ? ` ${className}` : ''}`}>
      {(title || actions) && (
        <header className="card__head">
          {title ? <h2 className="card__title">{title}</h2> : <span />}
          {actions}
        </header>
      )}
      {padded ? <div className="card__body">{children}</div> : children}
      {footer ? <footer className="card__foot">{footer}</footer> : null}
    </section>
  )
}

export function Button({ variant = 'primary', size, block, icon, children, className = '', ...props }) {
  const classes = ['btn', `btn--${variant}`, size === 'sm' ? 'btn--sm' : '', block ? 'btn--block' : '', className]
    .filter(Boolean)
    .join(' ')
  return (
    <button className={classes} type="button" {...props}>
      {icon ? <Icon name={icon} size={16} /> : null}
      {children}
    </button>
  )
}

export function IconButton({ icon, label, danger, ...props }) {
  return (
    <button className={`icon-btn${danger ? ' icon-btn--danger' : ''}`} type="button" title={label} aria-label={label} {...props}>
      <Icon name={icon} size={16} />
    </button>
  )
}

const TONES = {
  Active: 'green',
  Available: 'green',
  Online: 'green',
  Completed: 'green',
  Confirmed: 'green',
  Inactive: 'red',
  Unavailable: 'red',
  Offline: 'red',
  'In session': 'blue',
  Pending: 'orange',
  Reviewed: 'blue',
  'False Positive': 'slate',
  Admin: 'blue',
  Proctor: 'slate',
}

export function Badge({ children, tone, dot = true }) {
  const resolved = tone || TONES[children] || 'slate'
  return (
    <span className={`badge badge--${resolved}`}>
      {dot ? <span className="badge__dot" /> : null}
      {children}
    </span>
  )
}

export function Field({ label, error, hint, required, children }) {
  return (
    <label className="field">
      {label ? (
        <span className="field__label">
          {label}
          {required ? <span> *</span> : null}
        </span>
      ) : null}
      {children}
      {error ? <span className="field__error">{error}</span> : hint ? <span className="field__hint">{hint}</span> : null}
    </label>
  )
}

export function Input({ invalid, ...props }) {
  return <input className={`input${invalid ? ' input--error' : ''}`} {...props} />
}

export function SelectInput({ invalid, children, ...props }) {
  return (
    <select className={`select-input${invalid ? ' select-input--error' : ''}`} {...props}>
      {children}
    </select>
  )
}

export function SearchBar({ value, onChange, placeholder = 'Search...' }) {
  return (
    <label className="search">
      <Icon name="search" size={16} />
      <input value={value} onChange={(event) => onChange(event.target.value)} placeholder={placeholder} />
    </label>
  )
}

export function Pagination({ page, pages, total, perPage, onChange }) {
  if (!pages || pages < 2) {
    return total ? (
      <div className="pagination">
        <span className="pagination__info">
          {total} {total === 1 ? 'result' : 'results'}
        </span>
      </div>
    ) : null
  }
  const numbers = Array.from({ length: pages }, (_, index) => index + 1)
  const from = (page - 1) * perPage + 1
  const to = Math.min(page * perPage, total)
  return (
    <div className="pagination">
      <span className="pagination__info">
        {from}–{to} of {total}
      </span>
      <div className="pagination__pages">
        <button className="page-btn" onClick={() => onChange(page - 1)} disabled={page === 1}>
          <Icon name="chevronLeft" size={14} />
        </button>
        {numbers.map((number) => (
          <button key={number} className={`page-btn${number === page ? ' is-active' : ''}`} onClick={() => onChange(number)}>
            {number}
          </button>
        ))}
        <button className="page-btn" onClick={() => onChange(page + 1)} disabled={page === pages}>
          <Icon name="chevronRight" size={14} />
        </button>
      </div>
    </div>
  )
}

export function EmptyState({ title = 'Nothing here yet', text, icon = 'file', action }) {
  return (
    <div className="state">
      <Icon name={icon} size={26} className="state__icon" />
      <div className="state__title">{title}</div>
      {text ? <p className="state__text">{text}</p> : null}
      {action}
    </div>
  )
}

export function ErrorState({ text = 'Something went wrong while loading this page.', onRetry }) {
  return (
    <div className="state state--error">
      <Icon name="alertCircle" size={26} className="state__icon" />
      <div className="state__title">Could not load data</div>
      <p className="state__text">{text}</p>
      {onRetry ? <Button variant="ghost" size="sm" icon="refresh" onClick={onRetry}>Try again</Button> : null}
    </div>
  )
}

export function LoadingState({ rows = 4 }) {
  return (
    <div className="loading-block">
      {Array.from({ length: rows }).map((_, index) => (
        <div className="skeleton" key={index} style={{ width: `${100 - index * 8}%` }} />
      ))}
    </div>
  )
}

export function Modal({ title, text, children, footer, onClose, width }) {
  useEffect(() => {
    const onKey = (event) => {
      if (event.key === 'Escape') onClose()
    }
    document.addEventListener('keydown', onKey)
    return () => document.removeEventListener('keydown', onKey)
  }, [onClose])

  return (
    <div className="modal-backdrop" onMouseDown={(event) => event.target === event.currentTarget && onClose()}>
      <div className="modal" style={width ? { maxWidth: width } : undefined} role="dialog" aria-modal="true" aria-label={title}>
        <div className="modal__head">
          <div>
            <h2 className="modal__title">{title}</h2>
            {text ? <p className="modal__text">{text}</p> : null}
          </div>
          <button className="icon-btn" onClick={onClose} aria-label="Close">
            <Icon name="close" size={16} />
          </button>
        </div>
        {children ? <div className="modal__body">{children}</div> : <div style={{ height: 8 }} />}
        {footer ? <div className="modal__foot">{footer}</div> : null}
      </div>
    </div>
  )
}

export function PageHead({ title, sub, actions, hideTitle }) {
  return (
    <div className="page-head">
      <div>
        {hideTitle ? null : <h1 className="page-head__title">{title}</h1>}
        {sub ? <p className="page-head__sub" style={hideTitle ? { marginTop: 0 } : undefined}>{sub}</p> : null}
      </div>
      {actions ? <div className="row">{actions}</div> : null}
    </div>
  )
}
