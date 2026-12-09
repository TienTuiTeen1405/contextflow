import type { Turn } from "../api/chat.api";

export function TurnSelection({
  turns,
  selected,
  onChange,
}: {
  turns: Turn[];
  selected: string[];
  onChange: (ids: string[]) => void;
}) {
  return (
    <fieldset className="space-y-1">
      <legend className="mb-2 text-sm font-medium">Lượt trao đổi</legend>
      {turns.length === 0 && (
        <p className="text-sm text-muted-foreground">
          Chưa có lượt trao đổi để chọn.
        </p>
      )}
      {turns.map((turn) => {
        const text = turn.userContentBlocks.find(
          (block) => block.type === "TEXT",
        );
        return (
          <label
            key={turn.id}
            className="flex min-h-11 items-center gap-3 rounded-lg border border-border px-3 text-sm"
          >
            <input
              type="checkbox"
              checked={selected.includes(turn.id)}
              onChange={(event) => {
                const ids = new Set(selected);
                if (event.target.checked) ids.add(turn.id);
                else ids.delete(turn.id);
                onChange(
                  turns.filter(({ id }) => ids.has(id)).map(({ id }) => id),
                );
              }}
            />
            <span className="min-w-0 truncate">
              #{turn.sequenceNo} · {text?.text ?? turn.assistantText}
            </span>
          </label>
        );
      })}
    </fieldset>
  );
}
