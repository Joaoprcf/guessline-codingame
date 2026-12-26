import { GraphicEntityModule } from './entity-module/GraphicEntityModule.js';
import { TooltipModule } from './tooltip-module/TooltipModule.js';
import { ToggleModule } from './toggle-module/ToggleModule.js';
import { EndScreenModule } from './endscreen-module/EndScreenModule.js';

// Align tooltip transitions with Curve.NONE board steps (t=1 normally, t=0.01 on terminal reveal frame).
class BoardTooltips extends TooltipModule {
  handleFrameData (frameInfo, data) {
    const frame = super.handleFrameData(frameInfo, data);
    frame.frameDuration = frameInfo.frameDuration || 600;
    return frame;
  }

  updateScene (previousData, currentData, progress) {
    const threshold = (currentData && currentData.frameDuration > 1000) ? 0.01 : 1;
    const active = (progress < threshold) ? (previousData || currentData) : currentData;
    super.updateScene(previousData, active, progress);
  }
}

export const modules = [
  GraphicEntityModule,
  BoardTooltips,
  ToggleModule,
  EndScreenModule
];

export const playerColors = [
  '#3B82F6',
  '#EF4444'
];

export const gameName = 'Guessline';

export const options = [
  ToggleModule.defineToggle({
    toggle: 'clueTags',
    title: 'CLUE TAGS',
    values: {
      'ON': true,
      'OFF': false
    },
    default: true
  }),
  ToggleModule.defineToggle({
    toggle: 'messages',
    title: 'MESSAGES',
    values: {
      'ON': true,
      'OFF': false
    },
    default: true
  })
];
