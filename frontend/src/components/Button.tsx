interface ButtonProps {
    label: string,
    disabled?: boolean,
    type: 'button' | 'submit' | 'reset',
    className?: string,
    onClick?: () => void,
}

function Button({label, disabled = false, type, onClick, className}: ButtonProps) {
return (
<button type={ type } disabled={disabled} onClick={ onClick } className={className}>{ label }</button>
    )
}

export default Button;