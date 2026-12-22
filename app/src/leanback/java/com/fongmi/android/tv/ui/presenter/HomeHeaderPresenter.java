package com.fongmi.android.tv.ui.presenter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.leanback.widget.HorizontalGridView;
import androidx.leanback.widget.Presenter;

import com.fongmi.android.tv.bean.Vod;

import com.fongmi.android.tv.bean.HomeHeader;
import com.fongmi.android.tv.databinding.ItemHomeHeaderBinding;
import com.fongmi.android.tv.ui.activity.HomeActivity;
import com.fongmi.android.tv.ui.adapter.TypeAdapter;
import com.fongmi.android.tv.ui.custom.HeroCarouselView;
import com.fongmi.android.tv.ui.custom.HomeBackdrop;
import com.fongmi.android.tv.utils.ResUtil;

public class HomeHeaderPresenter extends Presenter {

    private final HomeActivity activity;
    private final TypeAdapter typeAdapter;
    private ItemHomeHeaderBinding binding;

    public HomeHeaderPresenter(HomeActivity activity) {
        this.activity = activity;
        this.typeAdapter = new TypeAdapter(activity);
    }

    public TypeAdapter getTypeAdapter() {
        return typeAdapter;
    }

    public View getView() {
        return binding == null ? null : binding.getRoot();
    }

    @NonNull
    @Override
    public Presenter.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent) {
        binding = ItemHomeHeaderBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);
        HorizontalGridView grid = binding.typeRecycler;
        grid.setHorizontalSpacing(ResUtil.dp2px(10));
        grid.setRowHeight(ViewGroup.LayoutParams.WRAP_CONTENT);
        grid.setAdapter(typeAdapter);
        binding.heroCarousel.setListener(new HeroCarouselView.Listener() {
            @Override
            public void onHeroChanged(@NonNull Vod vod) {
                binding.heroTitle.setText(vod.getName());
                binding.heroDesc.setText(vod.getRemarks());
                Integer seed = HomeBackdrop.seedOf(vod.getPic());
                if (seed != null) activity.onHeroSeed(vod, seed);
            }

            @Override
            public void onHeroClick(@NonNull Vod vod) {
                activity.onHeroClick(vod);
            }

            @Override
            public void onHeroSeed(@NonNull Vod vod, int seed) {
                activity.onHeroSeed(vod, seed);
            }
        });
        binding.hero.setOnClickListener(v -> {
            Vod vod = binding.heroCarousel.getCurrent();
            if (vod != null) activity.onHeroClick(vod);
        });
        return new Presenter.ViewHolder(binding.getRoot());
    }

    @Override
    public void onBindViewHolder(@NonNull Presenter.ViewHolder holder, Object item) {
        HomeHeader header = (HomeHeader) item;
        ItemHomeHeaderBinding b = ItemHomeHeaderBinding.bind(holder.view);
        if (header.heroes.isEmpty()) {
            b.hero.setVisibility(View.GONE);
            b.heroCarousel.release();
        } else {
            b.hero.setVisibility(View.VISIBLE);
            b.heroCarousel.setItems(header.heroes);
        }
        boolean hasTypes = !header.types.isEmpty();
        b.typeTitle.setVisibility(hasTypes ? View.VISIBLE : View.GONE);
        b.typeRecycler.setVisibility(hasTypes ? View.VISIBLE : View.GONE);
    }

    @Override
    public void onUnbindViewHolder(@NonNull Presenter.ViewHolder holder) {
    }
}