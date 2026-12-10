package common

import (
	"bytes"
	"encoding/base64"
	"testing"
)

func TestDecodeProxySubscription(t *testing.T) {
	plain := []byte("trojan://secret@example.com:443#Example\nvless://uuid@example.com:443?security=tls#VLESS\n")

	for name, data := range map[string][]byte{
		"plain":          plain,
		"base64":         []byte(base64.StdEncoding.EncodeToString(plain)),
		"raw base64":     []byte(base64.RawStdEncoding.EncodeToString(plain)),
		"raw url base64": []byte(base64.RawURLEncoding.EncodeToString(plain)),
		"wrapped":        []byte(base64.StdEncoding.EncodeToString(plain) + "\n"),
		"bom":            append([]byte{0xef, 0xbb, 0xbf}, plain...),
	} {
		t.Run(name, func(t *testing.T) {
			decoded, ok := DecodeProxySubscription(data)
			if !ok {
				t.Fatal("proxy subscription was not recognized")
			}
			if !bytes.Equal(decoded, bytes.TrimSpace(plain)) {
				t.Fatalf("decoded subscription = %q, want %q", decoded, bytes.TrimSpace(plain))
			}
		})
	}
}

func TestDecodeProxySubscriptionRejectsOtherContent(t *testing.T) {
	for name, data := range map[string][]byte{
		"yaml":            []byte("proxies:\n  - name: proxy\n    type: trojan\n"),
		"malformed yaml":  []byte("proxies: [\n"),
		"unsupported uri": []byte("wireguard://private-key@example.com:51820\n"),
		"mixed content":   []byte("trojan://secret@example.com:443\nnot-a-proxy\n"),
		"empty":           nil,
	} {
		t.Run(name, func(t *testing.T) {
			if decoded, ok := DecodeProxySubscription(data); ok {
				t.Fatalf("unexpected subscription: %q", decoded)
			}
		})
	}
}
