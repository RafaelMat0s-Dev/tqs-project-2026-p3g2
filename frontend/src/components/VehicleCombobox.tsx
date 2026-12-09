import { type KeyboardEvent, type Ref, useEffect, useId, useState } from "react";
import { FieldError } from "./FieldError";
import "./VehicleCombobox.css";

export interface VehicleChoice {
  value: string;
  label: string;
  keys: string[];
}

interface Props {
  choices: VehicleChoice[];
  value: string;
  onChange: (value: string) => void;
  error?: string;
  inputRef?: Ref<HTMLInputElement>;
}

function normalize(text: string): string {
  return text
    .normalize("NFD")
    .replace(/\p{Diacritic}/gu, "")
    .toLowerCase()
    .trim();
}

function matching(choices: VehicleChoice[], query: string): VehicleChoice[] {
  const wanted = normalize(query);
  if (wanted === "") {
    return choices;
  }
  return choices.filter((choice) => choice.keys.some((key) => normalize(key).includes(wanted)));
}

function countText(count: number): string {
  if (count === 0) {
    return "Nenhuma bicicleta encontrada";
  }
  return count === 1 ? "1 bicicleta encontrada" : `${count} bicicletas encontradas`;
}

export function VehicleCombobox({ choices, value, onChange, error, inputRef }: Props) {
  const id = useId();
  const listId = `${id}-lista`;
  const hintId = `${id}-ajuda`;
  const countId = `${id}-contagem`;
  const errorId = `${id}-erro`;
  const chosen = choices.find((choice) => choice.value === value);
  const [text, setText] = useState(chosen?.label ?? "");
  const [open, setOpen] = useState(false);
  const [active, setActive] = useState(-1);

  const query = chosen !== undefined && text === chosen.label ? "" : text;
  const shown = matching(choices, query);
  const expanded = open && shown.length > 0;
  const activeChoice = expanded && active >= 0 ? shown[active] : undefined;
  const optionId = (choice: VehicleChoice) => `${id}-opcao-${choice.value}`;

  useEffect(() => {
    if (activeChoice !== undefined) {
      document.getElementById(optionId(activeChoice))?.scrollIntoView?.({ block: "nearest" });
    }
  });

  function close() {
    setOpen(false);
    setActive(-1);
  }

  function pick(choice: VehicleChoice) {
    setText(choice.label);
    onChange(choice.value);
    close();
  }

  function type(next: string) {
    setText(next);
    setOpen(true);
    setActive(-1);
    if (value !== "") {
      onChange("");
    }
  }

  function move(step: 1 | -1) {
    if (shown.length === 0) {
      return;
    }
    if (!expanded) {
      setOpen(true);
      setActive(step === 1 ? 0 : shown.length - 1);
      return;
    }
    setActive((current) => {
      if (current < 0) {
        return step === 1 ? 0 : shown.length - 1;
      }
      return (current + step + shown.length) % shown.length;
    });
  }

  function keyDown(event: KeyboardEvent<HTMLInputElement>) {
    if (event.key === "ArrowDown" && event.altKey) {
      event.preventDefault();
      setOpen(true);
    } else if (event.key === "ArrowDown" || event.key === "ArrowUp") {
      event.preventDefault();
      move(event.key === "ArrowDown" ? 1 : -1);
    } else if (event.key === "Enter" && activeChoice !== undefined) {
      event.preventDefault();
      pick(activeChoice);
    } else if (event.key === "Escape") {
      event.preventDefault();
      if (expanded) {
        close();
      } else if (text !== "") {
        setText("");
        onChange("");
      }
    }
  }

  const describedBy = [hintId, countId, error ? errorId : undefined].filter(Boolean).join(" ");

  return (
    <div className="field">
      <label htmlFor={id}>Bicicleta</label>
      <div className="combobox">
        <div className="combobox-control">
          <input
            id={id}
            ref={inputRef}
            type="text"
            role="combobox"
            autoComplete="off"
            spellCheck={false}
            aria-autocomplete="list"
            aria-expanded={expanded}
            aria-controls={listId}
            aria-activedescendant={activeChoice ? optionId(activeChoice) : undefined}
            aria-invalid={error ? true : undefined}
            aria-describedby={describedBy}
            value={text}
            onChange={(event) => type(event.target.value)}
            onClick={() => setOpen(true)}
            onKeyDown={keyDown}
            onBlur={close}
          />
          <button
            type="button"
            className="combobox-toggle"
            tabIndex={-1}
            aria-label="Mostrar bicicletas"
            aria-controls={listId}
            aria-expanded={expanded}
            onMouseDown={(event) => event.preventDefault()}
            onClick={() => {
              document.getElementById(id)?.focus();
              if (expanded) {
                close();
              } else {
                setOpen(true);
              }
            }}
          >
            <svg aria-hidden="true" viewBox="0 0 16 16" width="16" height="16">
              <path d="M3 6l5 5 5-5" fill="none" stroke="currentColor" strokeWidth="2" />
            </svg>
          </button>
        </div>
        <ul id={listId} role="listbox" aria-label="Bicicletas" className="combobox-list" hidden={!expanded}>
          {shown.map((choice, index) => (
            <li
              key={choice.value}
              id={optionId(choice)}
              role="option"
              aria-selected={index === active}
              className={index === active ? "combobox-option combobox-active" : "combobox-option"}
              onMouseDown={(event) => event.preventDefault()}
              onClick={() => pick(choice)}
            >
              {choice.label}
            </li>
          ))}
        </ul>
      </div>
      <p id={hintId} className="hint">
        Pelo código (ex.: 17) ou pelo hub.
      </p>
      <p id={countId} className="hint" aria-live="polite">
        {countText(shown.length)}
      </p>
      {error && <FieldError id={errorId}>{error}</FieldError>}
    </div>
  );
}
