package common

import (
	"fmt"

	"github.com/metacubex/mihomo/common/convert"
	mihomoconfig "github.com/metacubex/mihomo/config"
)

// UnmarshalProfile accepts Clash YAML and plain or Base64-encoded proxy URI
// lists. URI subscriptions are converted into a minimal selectable Clash
// configuration because they do not contain routing rules or proxy groups.
func UnmarshalProfile(data []byte) (*mihomoconfig.RawConfig, error) {
	rawConfig, err := mihomoconfig.UnmarshalRawConfig(data)
	if err == nil {
		return rawConfig, nil
	}

	subscription, ok := DecodeProxySubscription(data)
	if !ok {
		return nil, err
	}

	proxies, convertErr := convert.ConvertsV2Ray(subscription)
	if convertErr != nil {
		return nil, fmt.Errorf("invalid proxy URI subscription: %w", convertErr)
	}

	rawConfig = mihomoconfig.DefaultRawConfig()
	rawConfig.Proxy = proxies
	rawConfig.ProxyGroup = []map[string]any{{
		"name":    "GLOBAL",
		"type":    "select",
		"proxies": assignProxyNames(proxies),
	}}
	rawConfig.Rule = []string{"MATCH,GLOBAL"}

	return rawConfig, nil
}

func assignProxyNames(proxies []map[string]any) []string {
	// Reserve the built-in outbound names and the generated selector.
	used := map[string]bool{"DIRECT": true, "REJECT": true, "REJECT-DROP": true, "COMPATIBLE": true, "PASS": true, "PASS-RULE": true, "GLOBAL": true}
	next := make(map[string]int)
	names := make([]string, 0, len(proxies)+1)
	for _, proxy := range proxies {
		if name, ok := proxy["name"].(string); ok && name != "" {
			base := name
			for used[name] {
				next[base]++
				name = fmt.Sprintf("%s (%d)", base, next[base])
			}
			used[name] = true
			proxy["name"] = name
			names = append(names, name)
		}
	}

	return append(names, "DIRECT")
}
