# Design System Specification: The Urban Alchemist

## 1. Overview & Creative North Star
The Creative North Star for this system is **"The Neo-Brutalist Editorial."** This is not a quiet, background-dwelling UI; it is a loud, high-energy, and unapologetically bold framework that treats every screen like a premium magazine spread.

By marrying the "Urban Alchemist" vibe—gritty, mystical, and vibrant—with high-contrast structural elements, we break the "SaaS-template" look. We reject thin lines and subtle blurs in favor of **Chunky UI**, 2px solid strokes, and 8px hard-offset shadows. This is a system of physical weight and intentional asymmetry, where elements don't just sit on the screen—they "punch" through it.

---

## 2. Colors: Tonal Depth & High Contrast
This dual-theme system relies on high-contrast relationships to maintain its "Urban" edge.

### Light Mode: "The Alchemist’s Parchment"
- **Background:** `#FFF8F0` (Almond) — Provides a warm, premium editorial base.
- **Surface:** `#FFFFFF` — Used for cards and elevated containers.
- **Primary:** `#FB5157` (Crimson) — The high-energy heartbeat.
- **Accent:** `#FFB703` (Amber) — For highlights and secondary energy.
- **Text/Stroke:** `#2B2D42` — All borders and hard shadows.

### Dark Mode: "The Midnight District"
- **Background:** `#1A1C2C` (Deep Navy) — A sophisticated, high-depth void.
- **Surface:** `#2B2D42` (Darker Navy) — Nested containers.
- **Primary:** `#FF5A5F` (Vibrant Crimson) — Tuned for higher luminescence on dark.
- **Accent:** `#FFC300` (Bright Gold) — Maximum contrast against Navy.
- **Text:** `#F1F1F1` — High legibility off-white.
- **Shadows:** `#000000` — Hard, unblended offset.

### The "Solid-State" Rule
Unlike traditional systems that use soft shadows to imply elevation, this system uses **Solid Offsets**.
- All interactive containers must have a **2px solid border** (using `#2B2D42` in light or `#F1F1F1` in dark) and an **8px hard-offset shadow** (0px blur).
- **Surface Hierarchy:** Treat the UI as stacked slabs. Use `surface_container` tokens to create "indentations" in the layout. An inner section should be `surface_dim` to look like it has been "carved out" of the main surface.

---

## 3. Typography: Editorial Authority
We utilize a heavy-weight typographic scale to mirror the "chunky" visual language.

| Level | Font Family | Weight | Size | Usage |
| :--- | :--- | :--- | :--- | :--- |
| **Display** | Rubik | 900 | 3.5rem | Hero moments, aggressive headlines |
| **Headline** | Rubik | 900 | 2.0rem | Section headers |
| **Title** | Nunito | 700 | 1.125rem | Card titles, sub-headers |
| **Body** | Nunito | 600 | 1.0rem | Standard reading, descriptions |
| **Label** | Rubik | 700 | 0.75rem | Buttons, Chips, Overlines |

**Editorial Intent:** Use tight letter-spacing (-0.02em) on Rubik headings to create a dense, "blocky" feel that complements the 2px borders.

---

## 4. Elevation & Depth: The Offset Principle
We replace "elevation" (Z-axis) with "Impact" (Shadow Weight).

- **The Layering Principle:** Depth is achieved through the **8px Solid Offset**.
    - **Light Mode Shadow:** `#2B2D42` at 100% opacity.
    - **Dark Mode Shadow:** `#000000` at 100% opacity.
- **The "No-Softness" Mandate:** Box-shadows must have **0px blur**. We are creating a physical, comic-book-inspired "pop" rather than a digital glow.
- **Interaction Depth:** When an element is "pressed," the 8px shadow transitions to 2px, and the element translates +6px on the X and Y axis to simulate the physical act of pushing a button into the page.

---

## 5. Components

### Buttons
- **Primary:** Crimson background, 2px stroke, 8px hard shadow. Text is Rubik 700.
- **States:**
    - *Hover:* Shadow increases to 10px.
    - *Active:* Element shifts 6px down/right, shadow shrinks to 2px.
- **Radius:** Fixed at `lg` (2rem/32px) for a "pill" look or `md` (1.5rem/24px) for a chunky slab.

### Cards
- **Construction:** `surface` background + 2px stroke + 8px hard shadow.
- **Padding:** Always use `spacing.6` (2rem) to give the bold typography room to breathe.
- **Transition:** In Dark Mode, the 2px stroke shifts to the `Text` color (`#F1F1F1`) to maintain the silhouette against the deep navy background.

### Input Fields
- **Style:** `surface_container_lowest` with a 2px stroke.
- **Focus State:** Stroke color shifts to `Accent` (Amber/Gold), and the hard shadow appears instantly.
- **Radius:** 12px (Custom) to provide a slightly more "functional" feel than the ultra-round buttons.

### Chips & Tags
- **Style:** High-contrast background (Primary or Accent), no shadow, 2px stroke.
- **Typography:** `label-md` (Rubik 700).

---

## 6. Do's and Don'ts

### Do:
- **Use Asymmetry:** Place hard shadows only on the bottom-right of elements.
- **Embrace White Space:** High-contrast elements need "air." Use `spacing.8` or `spacing.10` between major sections.
- **Overprint Text:** Allow headings to slightly overlap image containers or offset shadows for a "collaged" look.

### Don't:
- **No 1px Lines:** Ever. If a border exists, it is 2px minimum. If it’s not 2px, use a color-block change to define the boundary.
- **No Gradients:** Keep colors flat and punchy. The "soul" comes from the hard shadows and bold color pairings, not faux-lighting.
- **No Transparency:** Avoid 50% opacities. If you need a secondary color, use the `dim` or `container` tokens from the palette.

---

## 7. Component Transitions (Light to Dark)
When switching themes, the logic follows a "Contrast Inversion" pattern:
1. **The Stroke Flip:** In Light mode, borders match the dark text. In Dark mode, borders match the light text.
2. **The Shadow Deepen:** The shadow color shifts from the Navy-Text (`#2B2D42`) to pure black (`#000000`), increasing the "visual weight" to compensate for the dark background.
3. **The Crimson Shift:** We move from Crimson (`#FB5157`) to a slightly more vibrant, desaturated version (`#FF5A5F`) to ensure it "glows" against the navy without vibrating.
