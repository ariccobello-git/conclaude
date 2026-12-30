jest.mock('react-native-webrtc', () => ({}));
jest.mock('react-native', () => ({
  Platform: {
    isTV: true,
    OS: 'android',
    Version: 30,
    select: (o: any) => o.android,
  },
  NativeModules: {},
  DeviceEventEmitter: {emit: () => {}, addListener: () => {}},
}));
jest.mock('../src/store/settingStore', () => ({
  getSettings: () => ({resolution: 720, fast_response: true}),
}));
jest.mock('../src/store/serverStore', () => ({getServerData: () => null}));

import WebRTCClient from '../src/webrtc';
import GamepadDriver from '../src/webrtc/Driver/Gamepad';
import InputChannel from '../src/webrtc/Channel/Input';

const pad = {GamepadIndex: 0, RightTrigger: 0, A: 0};

describe('fast response', () => {
  const setup = () => {
    jest.useFakeTimers();
    const client: any = new WebRTCClient();
    client._inputDriver = {run: () => {}, _isVirtualButtonPressing: false};
    const input: any = new InputChannel('input', client);
    client._webrtcChannelProcessors = {input};
    const sent: any[] = [];
    input.send = (x: any) => sent.push(x);
    return {client, input, sent};
  };

  it('sends a press at once, without waiting for a timer', () => {
    const {client, input, sent} = setup();
    input.start();
    sent.length = 0;
    client.pushGamepadState({...pad, RightTrigger: 1});
    expect(sent).toHaveLength(1);
    client.pushGamepadState(pad);
    expect(sent).toHaveLength(2);
    jest.advanceTimersByTime(40);
    expect(sent).toHaveLength(2);
    input.onClose({});
  });

  it('repeats an untouched pad ten times a second, a change right away', () => {
    const queued: any[] = [];
    jest.useFakeTimers();
    const driver: any = new GamepadDriver();
    const app: any = {
      _gpState: {...pad},
      _polling_rate: 62.5,
      getChannelProcessor: () => ({
        queueGamepadStates: (x: any) => queued.push(x[0]),
      }),
    };
    driver.setApplication(app);
    driver.run();
    jest.advanceTimersByTime(1000);
    expect(queued.length).toBeGreaterThanOrEqual(9);
    expect(queued.length).toBeLessThanOrEqual(12);
    const before = queued.length;
    app._gpState.RightTrigger = 1;
    jest.advanceTimersByTime(17);
    expect(queued).toHaveLength(before + 1);
    expect(queued[before].RightTrigger).toBe(1);
    driver.stop();
  });

  it('sends nothing before the channel starts or after it closes', () => {
    const {client, input, sent} = setup();
    client.pushGamepadState(pad);
    expect(sent).toHaveLength(0);
    input.start();
    input.onClose({});
    sent.length = 0;
    client.pushGamepadState(pad);
    expect(sent).toHaveLength(0);
  });

  it('gives sound its own stream and leaves the picture alone', () => {
    const {client} = setup();
    const sdp =
      'v=0\r\nm=audio 9 X 111\r\na=msid:s a0\r\na=ssrc:1 msid:s a0\r\nm=video 9 X 96\r\na=msid:s v0\r\n';
    expect(client.untieAudio(sdp)).toBe(
      'v=0\r\nm=audio 9 X 111\r\na=msid:conclaude-audio a0\r\na=ssrc:1 msid:conclaude-audio a0\r\nm=video 9 X 96\r\na=msid:s v0\r\n',
    );
  });
});
