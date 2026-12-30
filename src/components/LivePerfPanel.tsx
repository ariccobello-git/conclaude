import React from 'react';
import PerfPanel from './PerfPanel';
import type {LiveValue} from '../utils/liveValue';

type Props = {
  source: LiveValue<any>;
  streamType?: string;
  onClose?: () => void;
};

const LivePerfPanel = ({source, ...rest}: Props) => {
  const performance = React.useSyncExternalStore(source.subscribe, source.get);
  return <PerfPanel performance={performance} {...rest} />;
};

export default LivePerfPanel;
