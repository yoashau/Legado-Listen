/// <reference types="vite/client" />

import dockMap from '../assets/natural-dock.png?inline';
import orbMap from '../assets/natural-orb.png?inline';
import cardMap from '../assets/natural-card.png?inline';
import listMap from '../assets/natural-list.png?inline';
import sheetMap from '../assets/natural-sheet.png?inline';

// The maps pull the backdrop inward near the rim and ease to neutral before the content.
const lenses = [
  { id: 'natural-dock-lens', image: dockMap, scale: 0.36 },
  { id: 'natural-orb-lens', image: orbMap, scale: 0.34 },
  { id: 'natural-card-lens', image: cardMap, scale: 0.34 },
  { id: 'natural-list-lens', image: listMap, scale: 0.34 },
  { id: 'natural-sheet-lens', image: sheetMap, scale: 0.32 },
];

export function LiquidGlassDefs() {
  return (
    <svg width="0" height="0" style={{ position: 'absolute' }} aria-hidden="true">
      <defs>
        {lenses.map(({ id, image, scale }) => (
          <filter
            key={id}
            id={id}
            x="0"
            y="0"
            width="1"
            height="1"
            filterUnits="objectBoundingBox"
            primitiveUnits="objectBoundingBox"
            colorInterpolationFilters="sRGB"
          >
            <feImage href={image} width="1" height="1" preserveAspectRatio="none" result="rim" />
            <feDisplacementMap in="SourceGraphic" in2="rim" scale={scale} xChannelSelector="R" yChannelSelector="G" />
          </filter>
        ))}
      </defs>
    </svg>
  );
}
