import React from 'react';
import {StyleSheet, View} from 'react-native';
import QRCode from 'react-native-qrcode-svg';
import {useGamepadNavigation} from '../utils/useGamepadNavigation';
import {Action, Body, C, Hints, Mark, Strong, Title} from './kit';
import {s} from './strings';

type Props = {
  active: boolean;
  busy: string;
  canSignInHere: boolean;
  code: any;
  onSignIn: () => void;
  onPhone: () => void;
  onCancelCode: () => void;
  onExit: () => void;
};

const Code = ({data}: {data: any}) => {
  const [left, setLeft] = React.useState(Number(data.expires_in) || 900);
  React.useEffect(() => {
    const timer = setInterval(() => setLeft(n => Math.max(0, n - 1)), 1000);
    return () => clearInterval(timer);
  }, []);
  const t = `${Math.floor(left / 60)}:${String(left % 60).padStart(2, '0')}`;
  return (
    <View style={styles.split}>
      <View style={styles.qr}>
        <QRCode value={data.verification_uri} size={208} color={C.night} />
      </View>
      <View style={styles.steps}>
        <Title style={styles.codeTitle}>{s('phoneTitle')}</Title>
        <Strong>1. {s('phoneStep1')}</Strong>
        <Body style={styles.step}>
          {s('phoneOr', {
            url: String(data.verification_uri).replace('https://', ''),
          })}
        </Body>
        <Strong>2. {s('phoneStep2')}</Strong>
        <Title style={styles.code}>{data.user_code}</Title>
        <Strong>3. {s('phoneStep3')}</Strong>
        <Body style={styles.expires}>
          {left ? s('expiresIn', {t}) : s('phoneExpired')}
        </Body>
      </View>
    </View>
  );
};

const TvWelcome = (p: Props) => {
  const [at, setAt] = React.useState(0);
  const actions = [
    {icon: 'cellphone', label: s('signInPhone'), run: p.onPhone},
    ...(p.canSignInHere
      ? [{icon: 'television', label: s('signIn'), run: p.onSignIn}]
      : []),
  ];
  useGamepadNavigation({
    enabled: p.active,
    onLeft: () => setAt(0),
    onRight: () => setAt(actions.length - 1),
    onSelect: () => {
      if (!p.code && !p.busy) {
        actions[at]?.run();
      }
    },
    onBack: () => (p.code ? p.onCancelCode() : p.onExit()),
  });
  return (
    <View style={styles.root}>
      {p.code ? (
        <Code data={p.code} />
      ) : (
        <View style={styles.center}>
          <Mark size={84} />
          {p.busy ? (
            <Strong style={styles.busy}>{p.busy}</Strong>
          ) : (
            <>
              <Title style={styles.title}>{s('welcome')}</Title>
              <Body style={styles.help}>{s('welcomeHelp')}</Body>
              <View style={styles.actions}>
                {actions.map((a, i) => (
                  <Action
                    key={a.icon}
                    icon={a.icon}
                    label={a.label}
                    focused={i === at}
                  />
                ))}
              </View>
            </>
          )}
        </View>
      )}
      <View style={styles.foot}>
        <Hints
          items={
            p.code
              ? [['B', s('back')]]
              : p.busy
              ? [['B', s('exit')]]
              : [
                  ['A', s('open')],
                  ['B', s('exit')],
                ]
          }
        />
      </View>
    </View>
  );
};

export default TvWelcome;

const styles = StyleSheet.create({
  root: {flex: 1, backgroundColor: C.night},
  center: {flex: 1, alignItems: 'center', justifyContent: 'center'},
  busy: {marginTop: 26, fontSize: 18, lineHeight: 24},
  title: {marginTop: 26, fontSize: 38, lineHeight: 44},
  help: {marginTop: 8, fontSize: 17, lineHeight: 24},
  actions: {flexDirection: 'row', marginTop: 30, marginLeft: 12},
  split: {
    flex: 1,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
  },
  qr: {padding: 20, borderRadius: 14, backgroundColor: C.cloud},
  steps: {marginLeft: 52, width: 430},
  codeTitle: {marginBottom: 20},
  step: {marginLeft: 19, marginBottom: 14},
  code: {
    marginLeft: 19,
    marginVertical: 8,
    fontSize: 42,
    lineHeight: 50,
    letterSpacing: 4,
    color: C.bolt,
  },
  expires: {marginTop: 18, color: C.fog},
  foot: {position: 'absolute', right: 48, bottom: 16},
});
