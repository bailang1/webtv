package com.fongmi.android.tv.ui.presenter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.leanback.widget.HorizontalGridView;
import androidx.leanback.widget.Presenter;

import com.fongmi.android.tv.bean.HomeHeader;
import com.fongmi.android.tv.databinding.ItemHomeHeaderBinding;
import com.fongmi.android.tv.ui.activity.HomeActivity;
import com.fongmi.android.tv.ui.adapter.TypeAdapter;
import com.fongmi.android.tv.utils.ImgUtil;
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
        return new Presenter.ViewHolder(binding.getRoot());
    }

    private static String heroPic(String pic) {
        if (pic == null) return null;
        if (pic.contains("/view/photo/s_ratio_poster/")) return pic.replace("/view/photo/s_ratio_poster/", "/view/photo/l_ratio_poster/");
        return pic;
    }

    @Override
    public void onBindViewHolder(@NonNull Presenter.ViewHolder holder, Object item) {
        HomeHeader header = (HomeHeader) item;
        ItemHomeHeaderBinding b = ItemHomeHeaderBinding.bind(holder.view);
        if (header.hero == null) {
            b.hero.setVisibility(View.GONE);
        } else {
            b.hero.setVisibility(View.VISIBLE);
            b.heroTitle.setText(header.hero.getName());
            b.heroDesc.setText(header.hero.getRemarks());
            ImgUtil.load(header.hero.getName(), heroPic(header.hero.getPic()), b.heroBackdrop);
            b.hero.setOnClickListener(v -> activity.onHeroClick(header.hero));
        }
        boolean hasTypes = !header.types.isEmpty();
        b.typeTitle.setVisibility(hasTypes ? View.VISIBLE : View.GONE);
        b.typeRecycler.setVisibility(hasTypes ? View.VISIBLE : View.GONE);
    }

    @Override
    public void onUnbindViewHolder(@NonNull Presenter.ViewHolder holder) {
    }
}