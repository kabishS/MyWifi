export default function Button({ variant = 'primary', full = false, className = '', ...props }) {
  const classes = ['btn', `btn--${variant}`, full && 'btn--full', className].filter(Boolean).join(' ')
  return <button type="button" className={classes} {...props} />
}
