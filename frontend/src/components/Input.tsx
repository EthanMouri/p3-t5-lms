interface InputProps {
    label: string,
    value: string,
    type: 'text' | 'email' | 'password',
    onChange: (value: string) => void,
    error?: string,
}

function Input({ label, value, type, onChange, error }: InputProps) {
    function handleChange(event: React.ChangeEvent<HTMLInputElement>) {
        onChange(event.target.value);
    }

    return (
        <div className="flex flex-col h-auto">
            <label htmlFor={label} className="text-sm">{ label }</label>
            <input id={label} name={label} type={type} placeholder={`Enter your ${label}`} value={value.trim()} onChange={handleChange} className="rounded-md p-1 border-2 border-[#006494] py-1 bg-gray-50" />
            <p className="text-xs text-red-500">{error}</p>
        </div>
    )
}

export default Input