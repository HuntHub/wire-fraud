type FormFieldProps = {
  label: string;
  value: string;
  onChange: (value: string) => void;
  inputMode?: "decimal" | "text";
};

export function FormField({ label, value, onChange, inputMode }: FormFieldProps) {
  const id = label.toLowerCase().replace(/\s+/g, "-");
  return (
    <label className="block text-sm font-semibold" htmlFor={id}>
      {label}
      <input
        id={id}
        inputMode={inputMode}
        className="mt-1 w-full min-w-0 max-w-full rounded-sm border border-line bg-white px-3 py-2 font-mono text-sm font-normal"
        value={value}
        onChange={(event) => onChange(event.target.value)}
      />
    </label>
  );
}
