# Design Tokens

ResolveAI dashboard design system. Implemented in `dashboard/src/styles/tokens.css` and Tailwind config.

## Color Palette

```css
:root {
  /* Surfaces */
  --canvas: #F6F8FB;
  --surface: #FFFFFF;
  --surface-subtle: #EEF2F6;
  --surface-elevated: #FFFFFF;

  /* Text */
  --ink: #172033;
  --ink-muted: #667085;
  --ink-subtle: #98A2B3;
  --ink-inverse: #FFFFFF;

  /* Brand */
  --primary: #2457D6;
  --primary-hover: #1D46AE;
  --primary-subtle: #EBF0FF;

  /* Semantic */
  --teal: #167D78;
  --teal-subtle: #E6F4F3;
  --amber: #B7791F;
  --amber-subtle: #FEF3E2;
  --danger: #C73535;
  --danger-subtle: #FEECEC;

  /* Borders & Focus */
  --border: #D9E0E8;
  --border-strong: #B8C4D0;
  --focus: #8CAEFF;
  --focus-ring: 0 0 0 3px rgba(140, 174, 255, 0.45);

  /* SLA States */
  --sla-on-track: var(--teal);
  --sla-at-risk: var(--amber);
  --sla-breached: var(--danger);
  --sla-paused: var(--ink-muted);
  --sla-met: var(--teal);

  /* Status Colors */
  --status-new: #475569;
  --status-triaged: #2457D6;
  --status-assigned: #6366F1;
  --status-in-progress: #2457D6;
  --status-waiting: var(--amber);
  --status-resolved: var(--teal);
  --status-closed: var(--ink-muted);
  --status-escalated: #9333EA;
  --status-duplicate: var(--ink-subtle);

  /* Priority */
  --priority-low: var(--ink-muted);
  --priority-medium: #2457D6;
  --priority-high: var(--amber);
  --priority-urgent: var(--danger);
}
```

## Typography

```css
:root {
  --font-heading: 'Manrope', system-ui, sans-serif;
  --font-body: 'Inter', system-ui, sans-serif;
  --font-mono: 'IBM Plex Mono', ui-monospace, monospace;

  /* Scale */
  --text-xs: 0.75rem;    /* 12px */
  --text-sm: 0.875rem;   /* 14px */
  --text-base: 1rem;     /* 16px */
  --text-lg: 1.125rem;   /* 18px */
  --text-xl: 1.25rem;    /* 20px */
  --text-2xl: 1.5rem;    /* 24px */
  --text-3xl: 1.875rem;  /* 30px */

  --leading-tight: 1.25;
  --leading-normal: 1.5;
  --leading-relaxed: 1.625;

  --weight-normal: 400;
  --weight-medium: 500;
  --weight-semibold: 600;
  --weight-bold: 700;
}
```

### Usage Rules

| Element | Font | Size | Weight |
|---------|------|------|--------|
| Page title | Manrope | text-2xl | semibold |
| Section heading | Manrope | text-lg | semibold |
| Nav items | Manrope | text-sm | medium |
| Body text | Inter | text-sm/base | normal |
| Ticket key | IBM Plex Mono | text-sm | medium |
| Timestamps | IBM Plex Mono | text-xs | normal |
| SLA countdown | IBM Plex Mono | text-sm | semibold |
| Badges | Inter | text-xs | medium |

## Spacing

Base unit: 4px

```
--space-1: 4px
--space-2: 8px
--space-3: 12px
--space-4: 16px
--space-5: 20px
--space-6: 24px
--space-8: 32px
--space-10: 40px
--space-12: 48px
```

## Border Radius

```
--radius-sm: 4px   /* badges, inputs */
--radius-md: 6px   /* buttons, cards */
--radius-lg: 8px   /* modals, panels */
```

Avoid excessive rounding. No pill-shaped cards.

## Shadows

Minimal use:

```css
--shadow-sm: 0 1px 2px rgba(23, 32, 51, 0.06);
--shadow-md: 0 4px 12px rgba(23, 32, 51, 0.08);
--shadow-drawer: -4px 0 24px rgba(23, 32, 51, 0.1);
```

## Motion

```css
--duration-fast: 160ms;
--duration-normal: 200ms;
--duration-slow: 220ms;
--ease-out: cubic-bezier(0.16, 1, 0.3, 1);
--ease-in-out: cubic-bezier(0.45, 0, 0.55, 1);
```

Framer Motion presets:
- Page transition: opacity + y(8px), 200ms
- Timeline entry: opacity + y(4px), 160ms
- Notification slide: x(100%) → 0, 200ms
- Modal: opacity + scale(0.98→1), 200ms

```css
@media (prefers-reduced-motion: reduce) {
  *, *::before, *::after {
    animation-duration: 0.01ms !important;
    transition-duration: 0.01ms !important;
  }
}
```

## Layout

```css
--sidebar-width: 240px;
--sidebar-collapsed: 64px;
--topbar-height: 56px;
--content-max-width: 1440px;
--ticket-panel-width: 360px;
```

### Breakpoints (Tailwind)

```
sm: 640px
md: 768px
lg: 1024px
xl: 1280px
```

## Component Patterns

### Buttons

| Variant | Background | Text | Border |
|---------|------------|------|--------|
| Primary | --primary | white | none |
| Secondary | --surface | --ink | --border |
| Ghost | transparent | --ink-muted | none |
| Danger | --danger | white | none |

### Badges (Status/Priority)

- Subtle background (--*-subtle), colored text
- Never rely on color alone — include text label

### Tables

- Sticky header on scroll
- Row hover: --surface-subtle
- Mobile: convert to definition lists

### Forms

- Label above input
- Error text in --danger below field
- Focus ring: --focus-ring

### Empty States

- Muted illustration or icon
- Clear heading + actionable CTA
- No oversized hero sections

## Accessibility

- Minimum contrast ratio 4.5:1 for body text
- Focus visible on all interactive elements
- Status communicated with text + icon + color
- Skip link to main content
- Live regions for notifications and SLA updates

## Anti-Patterns (Do Not Use)

- Purple gradients
- Glassmorphism / backdrop blur cards
- Neon glow effects
- Emoji in UI chrome
- Random decorative blobs
- Red for non-destructive/non-breach states
- Animating every card on render
- Floating shadow on every element
