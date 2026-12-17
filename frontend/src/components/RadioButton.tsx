interface RadioButtonProps {
    question: string,
    value: string,
    choices: string[],
    onChange: (value: string) => void,
    error?: string,
}

function RadioButton({question, value, choices, onChange, error}: RadioButtonProps) {
    return (
        <div className="bg-gray-100 p-3 rounded-xl border border-gray-300 shadow-[inset_0_2px_6px_rgba(0,0,0,0.12)]">
            <p>{question}</p>
            <label className="block text-sm text-gray-700" >Please select one: </label>
            <div className="flex flex-col-2 justify-around">
                {choices.map((choice) => (
                    <label>
                        <input className="mx-2" type="radio" value={choice} checked={value === choice} onChange={() => onChange(choice)} />
                        {choice}
                    </label>
                ))}
            </div>
            <p className="text-xs text-red-500">{error}</p>
        </div>
    );
}

export default RadioButton;