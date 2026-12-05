type FormFieldProps = {
  label: string;
  value: string;
  onChange: (value: string) => void;
  inputMode?: "decimal" | "text";
  readOnly?: boolean;
};

export function FormField({ label, value, onChange, inputMode, readOnly = false }: FormFieldProps) {
  const id = label.toLowerCase().replace(/\s+/g, "-");
  return (
    <label className="block text-sm font-semibold" htmlFor={id}>
      <span className="block">{label}</span>
      <input
        id={id}
        inputMode={inputMode}
        readOnly={readOnly}
        className={`mt-1 w-full min-w-0 max-w-full rounded-sm border border-line px-3 py-2 font-mono text-base font-normal ${
          readOnly ? "bg-paper text-[#4C6578]" : "bg-white"
        }`}
        value={value}
        onChange={(event) => onChange(event.target.value)}
      />
    </label>
  );
}
